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
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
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
import kotlinx.coroutines.flow.collectLatest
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

/**
 * Política pura para pausar/congelar o motor de animação do céu dinâmico (e partículas)
 * sempre que as Definições ou overlays/diálogos modais cobrirem o ecrã, evitando redraws
 * contínuos de camadas RGBA a ecrã inteiro atrás dos menus (mantendo 60 FPS na UI).
 * Em modo de pré-visualização explícita do wallpaper (`isPreviewMode = true`), mantém a animação ativa.
 */
internal object SkyAnimationPausePolicy {
    fun shouldPauseWallpaperAnimation(
        isSettingsOpen: Boolean,
        hasFullscreenOrModalOverlay: Boolean,
        isPreviewMode: Boolean = false,
        isScreensaverActive: Boolean = false,
    ): Boolean = !isScreensaverActive && !isPreviewMode && (isSettingsOpen || hasFullscreenOrModalOverlay)

    fun shouldRunFrameClock(
        isAnimated: Boolean,
        isAnimationPaused: Boolean,
    ): Boolean = isAnimated && !isAnimationPaused
}

internal object WallpaperModalOverlayPolicy {
    fun hasActiveModal(
        showBannerUpdaterDialog: Boolean = false,
        weatherDetailOpen: Boolean = false,
        showHomeCityPicker: Boolean = false,
        showUpdateBanner: Boolean = false,
        showPostUpdateBanner: Boolean = false,
        hasExternalModalOverlay: Boolean = false,
        homeLocalModalActive: Boolean = false,
        appsLocalModalActive: Boolean = false,
        modalBlurActive: Boolean = false,
    ): Boolean = showBannerUpdaterDialog ||
        weatherDetailOpen ||
        showHomeCityPicker ||
        showUpdateBanner ||
        showPostUpdateBanner ||
        hasExternalModalOverlay ||
        homeLocalModalActive ||
        appsLocalModalActive ||
        modalBlurActive
}

/** Limite de 30 FPS para animações meteorológicas no perfil Animado Fluido (UI mantém 60 FPS). */
internal const val MINIMAL_SKY_ANIMATED_FRAME_NANOS = 33_333_333L
private const val SKY_TRANSITION_DURATION_MS = SKY_CROSSFADE_DURATION_MS
private const val SKY_PREVIEW_TRANSITION_DURATION_MS = 450
private val SkyTransitionEasing = CubicBezierEasing(0.25f, 0.10f, 0.25f, 1.00f)

/** Limites de crepúsculo limpo: Lua apenas <= -7.5°, Sol apenas >= -1.5° (crepúsculo sem astros). */
internal const val MOON_MAX_VISIBLE_SOLAR_ELEVATION_DEG = -7.5f
internal const val MOON_FULL_NIGHT_SOLAR_ELEVATION_DEG = -13.0f
internal const val SUN_MIN_VISIBLE_SOLAR_ELEVATION_DEG = -1.5f
internal const val SUN_FULL_VISIBLE_SOLAR_ELEVATION_DEG = 1.5f

internal const val MOON_SPRITE_SIZE_FRACTION_OF_MIN_DIM = 0.142f
internal const val MOON_SPRITE_MIN_SIZE_PX = 72f
internal const val MOON_SPRITE_MAX_SIZE_PX = 160f
internal const val MOON_HALO_RADIUS_FACTOR = 1.35f
internal const val MOON_HALO_PEAK_FACTOR = 0.22f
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
    // Oclusão física real nas nuvens; mantém brilho lunar difuso apenas em noites nubladas no screensaver estático
    if (moonPhaseIndex !in 3..5 || moonIllumination < 0.55f) return 0f
    val condFactor = when (condition) {
        DomainWeatherCondition.PARTLY_CLOUDY -> 0.26f
        DomainWeatherCondition.OVERCAST -> 0.20f
        else -> 0f
    }
    if (condFactor <= 0f) return 0f
    val nightVis = resolveMoonNightVisibility(solarElevationDeg)
    if (nightVis <= 0.005f) return 0f
    return (nightVis * condFactor * (0.45f + 0.55f * moonIllumination.coerceIn(0f, 1f))).coerceIn(0f, 0.30f)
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
 * `sunCore`, dupla corona DSLR puramente circular com `isDither = true` e brilhos laterais de horizonte).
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
 * Camadas meteorológicas fotográficas ativas para os 10 climas finais (100% atmosféricas, sem vidro).
 * - Animado (> 2 GB): 2 camadas *parallax* (`far` + `near`) na chuva/neve/granizo + relâmpago multi-pulso;
 * - Estático (<= 2 GB): distribuição estática limpa em todos os 10 climas + relâmpago imponente
 *   bem enquadrado nas trovoadas (posições/espelhamentos distintos entre Trovoada e Trovoada com Granizo).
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
    val hailFarAlpha: Float = 0f,
    val hailNearAlpha: Float = 0f,
    val sunBreakAlpha: Float = 0f,
    val staticLightningBoltAlpha: Float,
    val staticLightningAmbientAlpha: Float,
    val weatherTintColor: Color,
    val weatherTintBottomColor: Color = weatherTintColor,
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
    val recipe = resolveWeatherClimateRecipe(condition)
    val weatherDim = recipe.horizonVis.coerceIn(0.10f, 1.0f)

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

    // Sol presente em TODOS os 10 climas estritamente atrás das nuvens (oclusão física real):
    // reduzido ~35% em HEAVY_RAIN, THUNDERSTORM e THUNDERSTORM_HAIL para teto mais denso.
    val discVis = recipe.celestialVis.coerceIn(0f, 1f)
    val haloVis = recipe.coronaVis.coerceIn(0f, 1f)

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
        breakthroughAlpha = 0f,
        breakthroughScale = 1f,
        dawnHorizonGlowAlpha = dawnGlow,
        sunsetHorizonGlowAlpha = sunsetGlow,
    )
}

/**
 * Resolve o conjunto de overlays meteorológicos fotográficos para os 10 climas finais
 * a partir da receita calibrada em [resolveWeatherClimateRecipe].
 */
internal fun resolveWeatherPhotoOverlays(
    condition: DomainWeatherCondition,
    cloudCoverPercent: Int,
    solarElevationDeg: Float,
    moonIllumination: Float,
    isAnimated: Boolean,
): WeatherPhotoOverlaySpec {
    val recipe = resolveWeatherClimateRecipe(condition)
    val isDaytime = solarElevationDeg >= -4.5f
    val nightFactor = smoothstep(-2f, -12f, solarElevationDeg)
    val warmBell = smoothstep(-5f, 3f, solarElevationDeg) * (1f - smoothstep(8f, 22f, solarElevationDeg))
    val tintPhaseMult = lerpFloat(0.92f, 0.56f, nightFactor) * lerpFloat(1.0f, 0.68f, warmBell)

    val nightPartlyCloud = (0.76f + moonIllumination.coerceIn(0f, 1f) * 0.20f).coerceIn(0.76f, 0.96f)
    val upperCloudsAlpha = when (condition) {
        DomainWeatherCondition.CLEAR -> {
            val cover = cloudCoverPercent.coerceIn(0, 100) / 100f
            if (cloudCoverPercent >= 25) ((cover - 0.25f) * 0.28f).coerceIn(0f, 0.18f) else 0f
        }
        DomainWeatherCondition.PARTLY_CLOUDY -> if (isDaytime) recipe.cumulusAlpha else nightPartlyCloud
        else -> recipe.cumulusAlpha
    }

    val isStormCondition = condition.isStorm
    val overcastCanopyAlpha = if (!isStormCondition) recipe.stormCloudAlpha else 0f
    val stormCanopyAlpha = if (isStormCondition) recipe.stormCloudAlpha else 0f
    val lowMistAlpha = recipe.mistAlpha

    val rainFarAlpha = if (isAnimated) recipe.rainFarAlpha else (recipe.rainFarAlpha * 0.82f)
    val rainNearAlpha = if (isAnimated) recipe.rainNearAlpha else 0f
    val snowFarAlpha = if (isAnimated) recipe.snowFarAlpha else (recipe.snowFarAlpha * 0.72f)
    val snowNearAlpha = if (isAnimated) recipe.snowNearAlpha else 0f
    val hailFarAlpha = if (isAnimated) recipe.hailFarAlpha else (recipe.hailFarAlpha * 0.80f)
    val hailNearAlpha = if (isAnimated) recipe.hailNearAlpha else (recipe.hailNearAlpha * 0.48f)

    val staticLightningBoltAlpha = if (!isAnimated && recipe.hasLightning) recipe.staticLightningAlpha else 0f
    val staticLightningAmbientAlpha = if (!isAnimated && recipe.hasLightning) recipe.staticLightningGlowAlpha else 0f

    return WeatherPhotoOverlaySpec(
        upperCloudsAlpha = upperCloudsAlpha,
        overcastCanopyAlpha = overcastCanopyAlpha,
        stormCanopyAlpha = stormCanopyAlpha,
        lowMistAlpha = lowMistAlpha,
        rainFarAlpha = rainFarAlpha,
        rainNearAlpha = rainNearAlpha,
        snowFarAlpha = snowFarAlpha,
        snowNearAlpha = snowNearAlpha,
        hailFarAlpha = hailFarAlpha,
        hailNearAlpha = hailNearAlpha,
        sunBreakAlpha = recipe.sunBreakAlpha,
        staticLightningBoltAlpha = staticLightningBoltAlpha,
        staticLightningAmbientAlpha = staticLightningAmbientAlpha,
        weatherTintColor = recipe.tintTop,
        weatherTintBottomColor = recipe.tintBottom,
        weatherTintAlpha = (recipe.tintBaseAlpha * tintPhaseMult).coerceIn(0f, 0.76f),
    )
}

internal fun resolveMoonSpriteSizePx(minDimensionPx: Float): Float =
    (minDimensionPx * MOON_SPRITE_SIZE_FRACTION_OF_MIN_DIM)
        .coerceIn(MOON_SPRITE_MIN_SIZE_PX, MOON_SPRITE_MAX_SIZE_PX)

internal fun resolveMoonHaloRadiusPx(spriteSizePx: Float, haloScale: Float): Float =
    spriteSizePx * MOON_HALO_RADIUS_FACTOR * haloScale

internal fun resolveMoonHaloPeakAlpha(
    moonAlpha: Float,
    illumination: Float,
    pulse: Float = 0f,
): Float = (
    MOON_HALO_PEAK_FACTOR *
        moonAlpha *
        (0.24f + 0.76f * illumination.coerceIn(0.08f, 1f)) *
        (1f + pulse)
    ).coerceIn(0f, 0.24f)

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
    val recipe = resolveWeatherClimateRecipe(condition)
    return (resolveMoonNightVisibility(solarElevationDeg) * recipe.celestialVis).coerceIn(0f, 1f)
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
    val isDarkWeather = condition == DomainWeatherCondition.THUNDERSTORM ||
        condition == DomainWeatherCondition.THUNDERSTORM_HAIL ||
        condition == DomainWeatherCondition.HEAVY_RAIN ||
        condition == DomainWeatherCondition.LIGHT_RAIN ||
        condition == DomainWeatherCondition.SHOWERS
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
 * - Sol (`sprite_01_sun_day` + `sprite_02_sun_golden` + núcleo compacto e dupla corona DSLR circular
 *   `isDither = true` + brilhos de horizonte) + 7 fases lunares reais normalizadas;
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
    isAnimationPaused: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val memoryProfile = LocalPerformanceProfile.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val scheme = LocalPureGVisualScheme.current
    val noiseBrush = rememberAntiBandingNoiseBrush()
    val lifecycleOwner = LocalLifecycleOwner.current
    val isLowRamHardware = memoryProfile.isLowRamHardware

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

    val skyFrameCache = remember { SkyFrameCache() }

    DisposableEffect(lifecycleOwner, motionProfile.decodeTier) {
        val observer = LifecycleEventObserver { _, event ->
            when (WallpaperLifecycleAssetPolicy.shouldHoldAssetsForEvent(event)) {
                true -> isForegroundStarted = true
                false -> {
                    isForegroundStarted = false
                    skyFrameCache.clear()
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
            skyFrameCache.clear()
        }
    }

    LaunchedEffect(isAnimationPaused, isAnimated) {
        if (isAnimated && !isAnimationPaused) {
            skyFrameCache.releasePausedSnapshot()
        }
    }

    LaunchedEffect(assetRequest, isForegroundStarted, isLowRamHardware) {
        if (!isForegroundStarted) {
            skyFrameCache.clear()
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
                downscaleForLowRam = isLowRamHardware,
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
            downscaleForLowRam = isLowRamHardware,
        )
        loadedBitmaps = fullSet
        activeBitmaps = if (targetState == toState || !isAnimated || activeBitmaps.primarySky == null) {
            fullSet
        } else {
            mergeBitmapsForTransition(previous = activeBitmaps, target = fullSet)
        }
        readyAssetRequest = assetRequest
    }

    LaunchedEffect(targetState, readyAssetRequest, isAnimated, isAnimationPaused) {
        if (!shouldStartSkyTransition(
                targetChanged = targetState != toState,
                assetsReady = readyAssetRequest == assetRequest,
            )
        ) {
            return@LaunchedEffect
        }
        if (!isAnimated || isAnimationPaused) {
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
    val hailParticles = remember { buildPreallocatedHailParticles() }
    val skewMatrix = remember { Matrix() }
    val ditherPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.DITHER_FLAG) }
    val maskPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.DITHER_FLAG) }
    val layerPaint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val solarShaderCache = remember { SolarCoronaShaderCache() }
    val weatherScratch = remember { WeatherDrawScratch() }

    LaunchedEffect(isForegroundStarted) {
        if (!isForegroundStarted) {
            skyFrameCache.clear()
            solarShaderCache.clearBitmapShaders()
            weatherScratch.clearBitmapShaders()
        }
    }

    // Acumulador monotónico em Double (zero módulo global e zero perda de precisão após 24h+ na TV).
    // Chaveada apenas em (isAnimated, lifecycleOwner) para nunca reiniciar quando muda minuto/clima/fase.
    // Quando `isAnimationPaused` é verdadeiro (ex.: Definições ou overlays abertos), suspende o loop
    // `withFrameNanos` congelando o último frame estático e retoma suavemente sem saltos ao fechar.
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

    // Estrelas cadentes esporádicas na TV (20–45s), apenas Animado + fases noturnas + CLEAR/PARTLY_CLOUDY,
    // evitando nascer ou cruzar diretamente sobre o disco da Lua.
    var activeShootingStar by remember { mutableStateOf<ShootingStarState?>(null) }
    val allowShootingStars = SkyAnimationPausePolicy.shouldRunFrameClock(isAnimated, isAnimationPaused) &&
        effectiveCondition.allowsStars &&
        targetState.starVisibility > 0.08f
    LaunchedEffect(allowShootingStars, lifecycleOwner) {
        if (!allowShootingStars) {
            activeShootingStar = null
            return@LaunchedEffect
        }
        val rng = Random(8429)
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val gapSec = SHOOTING_STAR_MIN_GAP_SEC +
                    rng.nextFloat() * (SHOOTING_STAR_MAX_GAP_SEC - SHOOTING_STAR_MIN_GAP_SEC)
                delay((gapSec * 1_000f).toLong())
                val meteor = spawnShootingStarAvoidingMoon(
                    nowSec = elapsedSeconds,
                    moonX = targetState.moonX,
                    moonY = targetState.moonY,
                    moonVisible = targetState.moonAlpha > 0.05f && targetState.moonPhaseIndex > 0,
                    rng = rng,
                )
                activeShootingStar = meteor
                delay((meteor.durationSec * 1_000f).toLong() + 120L)
                if (activeShootingStar === meteor) {
                    activeShootingStar = null
                }
            }
        }
    }

    // Motor realista de descarga elétrica multi-pulso (~50ms pico -> ~80ms quebra -> ~70ms 2.º pico -> ~300ms decaimento)
    // com intervalos irregulares (8–18s na TV), ~28% sheet lightning interno e clarão reativo subtil (0.08–0.16).
    val lightningBoltAlpha = remember { Animatable(0f) }
    val lightningAmbientAlpha = remember { Animatable(0f) }
    val lightningReactiveFlash = remember { Animatable(0f) }
    var lightningOffsetX by remember { mutableFloatStateOf(-0.02f) }
    var lightningOffsetY by remember { mutableFloatStateOf(-0.02f) }
    var lightningFlipX by remember { mutableStateOf(false) }
    var lightningScale by remember { mutableFloatStateOf(1.12f) }

    val allowLightning = isStorm && SkyAnimationPausePolicy.shouldRunFrameClock(isAnimated, isAnimationPaused)
    LaunchedEffect(allowLightning, lifecycleOwner) {
        if (!allowLightning) {
            lightningBoltAlpha.snapTo(0f)
            lightningAmbientAlpha.snapTo(0f)
            lightningReactiveFlash.snapTo(0f)
            return@LaunchedEffect
        }
        val rng = Random(5107)
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val waitMs = rng.nextLong(LIGHTNING_TV_MIN_GAP_MS, LIGHTNING_TV_MAX_GAP_MS)
                delay(waitMs)

                val isSheetOnly = rng.nextFloat() < 0.28f
                lightningOffsetX = (rng.nextFloat() * 0.32f) - 0.16f
                lightningOffsetY = (rng.nextFloat() * 0.06f) - 0.04f
                lightningFlipX = rng.nextBoolean()
                lightningScale = 0.95f + rng.nextFloat() * 0.23f

                if (isSheetOnly) {
                    // Clarão interno difuso nas nuvens (sheet lightning) sem raio visível
                    lightningAmbientAlpha.snapTo(0.76f)
                    lightningReactiveFlash.snapTo(0.10f)
                    delay(65L)
                    lightningAmbientAlpha.snapTo(0.24f)
                    lightningReactiveFlash.snapTo(0.03f)
                    delay(75L)
                    lightningAmbientAlpha.snapTo(0.62f)
                    lightningReactiveFlash.snapTo(0.08f)
                    delay(65L)
                    lightningAmbientAlpha.animateTo(0.05f, animationSpec = tween(durationMillis = 320))
                    lightningReactiveFlash.animateTo(0f, animationSpec = tween(durationMillis = 280))
                } else {
                    // Pico 1 (~50 ms): descarga abrupta + clarão reativo subtil
                    lightningBoltAlpha.snapTo(0.92f)
                    lightningAmbientAlpha.snapTo(0.88f)
                    lightningReactiveFlash.snapTo(0.12f)
                    delay(50L)
                    // Quebra rápida (~80 ms)
                    lightningBoltAlpha.snapTo(0.12f)
                    lightningAmbientAlpha.snapTo(0.28f)
                    lightningReactiveFlash.snapTo(0.04f)
                    delay(80L)
                    // 2.º pico mais intenso (~70 ms)
                    lightningBoltAlpha.snapTo(1.00f)
                    lightningAmbientAlpha.snapTo(0.98f)
                    lightningReactiveFlash.snapTo(0.16f)
                    delay(70L)
                    // Extinção rápida do raio + decaimento suave (~300 ms)
                    lightningBoltAlpha.animateTo(0f, animationSpec = tween(durationMillis = 80))
                    lightningAmbientAlpha.animateTo(0.05f, animationSpec = tween(durationMillis = 300))
                    lightningReactiveFlash.animateTo(0f, animationSpec = tween(durationMillis = 260))
                }
            }
        }
    }

    val readabilityScrimColor = scheme.readabilityScrim
    val isGlassDay = scheme.profile.isGlass && scheme.isDay
    val useFullFrameSnapshot = SkyRenderCachePolicy.shouldUseFullFrameSnapshot(
        isAnimated = isAnimated,
        isAnimationPaused = isAnimationPaused,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(targetState.palette.stop0),
    ) {
        // ÚNICO CANVAS DE DESENHO OTIMIZADO PARA TBDR (Mali-G31 MP2):
        // 1) Snapshot único completo quando `isAnimationPaused = true` ou modo estático (Automático <= 2 GB):
        //    compõe o frame completo uma única vez em `Bitmap` em cache e executa 1 único blit opaco por frame.
        // 2) Modo Animado (regime permanente): pré-coze as camadas estáticas do céu (`primarySky` + `secondarySky`
        //    + `noiseBrush` + `horizonGlow` + `dawn/sunsetEdge` + astros/estrelas/`atmo-tint` em baixa RAM)
        //    num único `Bitmap` reutilizado e compõe apenas as folhas móveis leves (pré-feathered, sem ComposeShader)
        //    limitando a 1 folha de nuvens/neblina em dispositivos <= 2 GB RAM.
        // 3) Durante o breve crossfade (~1.4s) entre climas/fases, desenha em tempo real interpolado.
        Canvas(modifier = Modifier.fillMaxSize()) {
            val wInt = size.width.roundToInt().coerceAtLeast(1)
            val hInt = size.height.roundToInt().coerceAtLeast(1)
            val bitmaps = activeBitmaps
            val isTransitioning = isAnimated && !isAnimationPaused && transitionProgress.value < 0.999f
            val state = if (isAnimated) {
                lerpSkyRenderState(fromState, toState, transitionProgress.value)
            } else {
                targetState
            }
            val palette = state.palette
            val timeSec = if (isAnimated) elapsedSeconds else 0.0
            val recipe = resolveWeatherClimateRecipe(state.condition)
            val phaseLight = weatherScratch.getPhaseLightCalibration(
                solarElevationDeg = state.solarElevationDeg,
                isSolarAfternoon = state.isSolarAfternoon,
            )
            val phaseBlend = resolveSkyPhaseBlend(
                solarElevationDeg = state.solarElevationDeg,
                isSolarAfternoon = state.isSolarAfternoon,
            )
            val overlays = state.overlays
            val warmEdge = max(state.solarSpec.dawnHorizonGlowAlpha, state.solarSpec.sunsetHorizonGlowAlpha)
            val isDayVisual = state.solarElevationDeg >= -4.5f
            val boltFlash = if (isAnimated) lightningBoltAlpha.value else overlays.staticLightningBoltAlpha
            val ambientFlash = if (isAnimated) lightningAmbientAlpha.value else overlays.staticLightningAmbientAlpha
            val reactiveFlash = if (isAnimated) lightningReactiveFlash.value else 0f
            val denseAlpha = max(overlays.overcastCanopyAlpha, overlays.stormCanopyAlpha)
            val hasPrecip = overlays.rainFarAlpha > 0.008f ||
                overlays.snowFarAlpha > 0.008f ||
                overlays.hailFarAlpha > 0.008f ||
                overlays.hailNearAlpha > 0.008f

            val bakeSpec = SkyRenderCachePolicy.resolveBakeSpec(
                viewportWidthPx = wInt,
                viewportHeightPx = hInt,
                isLowRamHardware = isLowRamHardware,
            )
            val cloudPlan = SkyRenderCachePolicy.resolveAnimatedCloudLayerPlan(
                upperCloudsAlpha = overlays.upperCloudsAlpha,
                denseCanopyAlpha = denseAlpha,
                lowMistAlpha = overlays.lowMistAlpha,
                hasPrecip = hasPrecip,
                isLowRamHardware = isLowRamHardware,
            )
            val includeCelestialInStatic = useFullFrameSnapshot || isLowRamHardware
            val includeAtmoTintInStatic = useFullFrameSnapshot || isLowRamHardware
            val includeNoise = noiseBrush != null && !motionProfile.decodeTier.isStaticOptimized && !isLowRamHardware
            val staticKey = SkyStaticBakeKey(
                primarySkyAsset = bitmaps.primarySkyAsset,
                secondarySkyAsset = bitmaps.secondarySkyAsset,
                phaseBlendPct = (phaseBlend.blendFactor * 100f).roundToInt(),
                condition = state.condition,
                solarElevationHalfDeg = (state.solarElevationDeg * 2f).roundToInt(),
                isSolarAfternoon = state.isSolarAfternoon,
                sunArcStep = (state.sunArcProgress * 200f).roundToInt(),
                moonPhaseIndex = state.moonPhaseIndex,
                moonArcStep = (state.moonX * 200f).roundToInt(),
                isSouthernHemisphere = state.isSouthernHemisphere,
                cloudCoverPercent = effectiveCloudCover,
                viewportWidthPx = wInt,
                viewportHeightPx = hInt,
                bakeWidthPx = bakeSpec.widthPx,
                bakeHeightPx = bakeSpec.heightPx,
                useRgb565 = bakeSpec.useRgb565,
                includeNoise = includeNoise,
                includeCelestialInStatic = includeCelestialInStatic,
                includeAtmoTintInStatic = includeAtmoTintInStatic,
                foldUpperClouds = !useFullFrameSnapshot && cloudPlan.foldUpperCloudsToStatic,
                foldLowMist = !useFullFrameSnapshot && cloudPlan.foldLowMistToStatic,
                foldStormCanopy = !useFullFrameSnapshot && cloudPlan.foldStormCanopyToStatic,
                bitmapsSignature = computeSkyBitmapsSignature(bitmaps),
            )

            // Helper para compor a base estática do céu (reutilizado no bake estático e no snapshot pausado)
            val drawStaticSkyBase: DrawScope.(Boolean, Boolean, Boolean, Boolean, Boolean, Double, Boolean) -> Unit = {
                withCelestial,
                withAtmoTint,
                foldUpper,
                foldStorm,
                foldMist,
                celestialTimeSec,
                celestialAnimated,
                ->
                val primarySky = bitmaps.primarySky
                if (primarySky != null) {
                    drawFullBleedPlate(bitmap = primarySky, alpha = 1f, blendMode = BlendMode.Src)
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
                    if (includeNoise) {
                        drawRect(brush = noiseBrush)
                    }
                } else {
                    drawAtmosphericSkyGradient(
                        palette = palette,
                        horizonGlowX = state.horizonGlowX,
                        noiseBrush = if (includeNoise) noiseBrush else null,
                    )
                }

                if (withCelestial && state.starVisibility > 0.01f) {
                    drawMinimalSkyStars(
                        stars = stars,
                        visibility = state.starVisibility,
                        timeSec = celestialTimeSec,
                        twinkleEnabled = false,
                    )
                }

                val horizonAlpha = (recipe.horizonVis * phaseLight.horizonGlowAlpha).coerceIn(0f, 0.72f)
                if (horizonAlpha > 0.01f) {
                    val wave = if (celestialAnimated) {
                        val hPhase = computePeriodicPhase(celestialTimeSec, 13.0)
                        0.92f + 0.14f * sin(hPhase * 2f * PI.toFloat())
                    } else {
                        1.0f
                    }
                    val hCenter = Offset(size.width * state.horizonGlowX, size.height * 1.02f)
                    val hRadius = max(size.width * 0.70f, size.height * 0.62f)
                    val hPeak = (horizonAlpha * 0.42f * wave).coerceIn(0f, 0.48f)
                    if (hRadius > 0.5f && hPeak > 0.004f) {
                        val hShader = weatherScratch.getTransformedHorizonGlowShader(
                            colorA = phaseLight.horizonGlowColorA,
                            colorB = phaseLight.horizonGlowColorB,
                            cx = hCenter.x,
                            cy = hCenter.y,
                            radius = hRadius,
                        )
                        drawDitheredSolarCorona(
                            center = hCenter,
                            radius = hRadius,
                            alpha = hPeak,
                            shader = hShader,
                            screenXfermode = weatherScratch.screenXfermode,
                            ditherPaint = ditherPaint,
                        )
                    }
                }

                drawHorizonEdgeGlows(
                    dawnAlpha = state.solarSpec.dawnHorizonGlowAlpha,
                    sunsetAlpha = state.solarSpec.sunsetHorizonGlowAlpha,
                    ditherPaint = ditherPaint,
                    scratch = weatherScratch,
                )

                if (withCelestial) {
                    if (state.solarSpec.isVisible) {
                        drawPhotographicSunLayers(
                            spec = state.solarSpec,
                            sunDayBitmap = bitmaps.sunDay,
                            sunGoldenBitmap = bitmaps.sunGolden,
                            phaseLight = phaseLight,
                            timeSec = celestialTimeSec,
                            isAnimated = celestialAnimated,
                            ditherPaint = ditherPaint,
                            maskPaint = maskPaint,
                            layerPaint = layerPaint,
                            shaderCache = solarShaderCache,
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
                            timeSec = celestialTimeSec,
                            isAnimated = celestialAnimated,
                            ditherPaint = ditherPaint,
                            maskPaint = maskPaint,
                            layerPaint = layerPaint,
                            shaderCache = solarShaderCache,
                            scratch = weatherScratch,
                        )
                    }
                }

                if (withAtmoTint) {
                    if (overlays.weatherTintAlpha > 0.005f) {
                        drawDitheredLinearTint(
                            topColor = overlays.weatherTintColor,
                            bottomColor = overlays.weatherTintBottomColor,
                            alpha = overlays.weatherTintAlpha,
                            diagonal = state.condition == DomainWeatherCondition.SHOWERS,
                            ditherPaint = ditherPaint,
                            scratch = weatherScratch,
                        )
                    }
                    val sunBreakEff = (overlays.sunBreakAlpha * phaseLight.sunBreakMultiplier).coerceIn(0f, 0.72f)
                    if (sunBreakEff > 0.008f) {
                        val sbCenter = Offset(size.width * 0.18f, size.height * 0.42f)
                        val sbRadius = max(size.width * 0.44f, size.height * 0.54f)
                        val sbCore = if (warmEdge > 0.10f) Color(0xFFFFE0B4) else Color(0xFFF2F8FF)
                        val sbMid = if (warmEdge > 0.10f) Color(0xFFFFB87A) else Color(0xFFBAD4F2)
                        val sbPeak = (0.66f * sunBreakEff).coerceIn(0f, 0.62f)
                        if (sbRadius > 0.5f && sbPeak > 0.004f) {
                            val sbShader = weatherScratch.getTransformedSunBreakShader(
                                core = sbCore,
                                mid = sbMid,
                                cx = sbCenter.x,
                                cy = sbCenter.y,
                                radius = sbRadius,
                            )
                            drawDitheredSolarCorona(
                                center = sbCenter,
                                radius = sbRadius,
                                alpha = sbPeak,
                                shader = sbShader,
                                screenXfermode = weatherScratch.screenXfermode,
                                ditherPaint = ditherPaint,
                            )
                        }
                    }
                }

                if (foldUpper) {
                    bitmaps.upperClouds?.takeIf { overlays.upperCloudsAlpha > 0.008f }?.let { bmp ->
                        val upperTint = resolveUpperCloudsTint(
                            isDaytime = isDayVisual,
                            warmEdge = warmEdge,
                            isPartly = state.condition == DomainWeatherCondition.PARTLY_CLOUDY,
                        )
                        drawFullBleedPlate(
                            bitmap = bmp,
                            alpha = overlays.upperCloudsAlpha,
                            colorFilter = if (upperTint != Color.White) {
                                weatherScratch.getModulateColorFilter(TintFilterSlot.UPPER_CLOUDS, upperTint)
                            } else {
                                null
                            },
                        )
                    }
                }
                if (foldStorm) {
                    bitmaps.stormCanopy?.takeIf { denseAlpha > 0.008f }?.let { bmp ->
                        val denseTint = resolveDenseCloudsTint(
                            isDaytime = isDayVisual,
                            warmEdge = warmEdge,
                            isStorm = state.condition.isStorm,
                            isHailStorm = state.condition == DomainWeatherCondition.THUNDERSTORM_HAIL,
                            flashBoost = 0f,
                        )
                        drawFullBleedPlate(
                            bitmap = bmp,
                            alpha = denseAlpha,
                            colorFilter = if (denseTint != Color.White) {
                                weatherScratch.getModulateColorFilter(TintFilterSlot.STORM_CANOPY, denseTint)
                            } else {
                                null
                            },
                        )
                    }
                }
                if (foldMist) {
                    bitmaps.lowMist?.takeIf { overlays.lowMistAlpha > 0.008f }?.let { bmp ->
                        val mistTint = resolveLowMistTint(isDaytime = isDayVisual, warmEdge = warmEdge)
                        drawFullBleedPlate(
                            bitmap = bmp,
                            alpha = overlays.lowMistAlpha,
                            colorFilter = if (mistTint != Color.White) {
                                weatherScratch.getModulateColorFilter(TintFilterSlot.LOW_MIST, mistTint)
                            } else {
                                null
                            },
                        )
                    }
                }
            }

            // Helper para desenhar nuvens/neblina/relâmpago/precipitação
            val drawDynamicWeatherLayers: DrawScope.(Boolean, Double, Boolean) -> Unit = {
                animatedWeather,
                weatherTimeSec,
                useSnapshotFullLayers,
                ->
                val upperCloudsBmp = bitmaps.upperClouds
                val drawUpperNow = upperCloudsBmp != null &&
                    overlays.upperCloudsAlpha > 0.008f &&
                    (useSnapshotFullLayers || cloudPlan.animateUpperClouds)
                if (drawUpperNow) {
                    val upperTint = resolveUpperCloudsTint(
                        isDaytime = isDayVisual,
                        warmEdge = warmEdge,
                        isPartly = state.condition == DomainWeatherCondition.PARTLY_CLOUDY,
                    )
                    val preFeathered = if (animatedWeather && !useSnapshotFullLayers) {
                        skyFrameCache.getPreFeatheredCloudPlate(
                            slot = TintFilterSlot.UPPER_CLOUDS,
                            source = upperCloudsBmp,
                            targetWidthPx = bakeSpec.cloudFeatherWidthPx,
                            targetHeightPx = bakeSpec.cloudFeatherHeightPx,
                            applyRightSideMask = false,
                        )
                    } else {
                        null
                    }
                    drawConveyorWeatherPlate(
                        bitmap = upperCloudsBmp,
                        alpha = overlays.upperCloudsAlpha,
                        tintColor = upperTint,
                        durationSec = recipe.cumulusDurationSec,
                        timeSec = weatherTimeSec,
                        isAnimated = animatedWeather,
                        paneBAlphaMultiplier = recipe.cumulusPaneBAlpha,
                        rightSideMask = false,
                        maskPaint = maskPaint,
                        layerPaint = layerPaint,
                        tintSlot = TintFilterSlot.UPPER_CLOUDS,
                        scratch = weatherScratch,
                        preFeatheredBitmap = preFeathered,
                        skipSaveLayerRightMask = !cloudPlan.useSaveLayerRightMask && !useSnapshotFullLayers,
                    )
                }

                val stormCanopyBmp = bitmaps.stormCanopy
                val drawStormNow = stormCanopyBmp != null &&
                    denseAlpha > 0.008f &&
                    (useSnapshotFullLayers || cloudPlan.animateStormCanopy)
                if (drawStormNow) {
                    val denseTint = resolveDenseCloudsTint(
                        isDaytime = isDayVisual,
                        warmEdge = warmEdge,
                        isStorm = state.condition.isStorm,
                        isHailStorm = state.condition == DomainWeatherCondition.THUNDERSTORM_HAIL,
                        flashBoost = max(ambientFlash * 0.55f, reactiveFlash * 2.5f),
                    )
                    val preFeathered = if (animatedWeather && !useSnapshotFullLayers) {
                        skyFrameCache.getPreFeatheredCloudPlate(
                            slot = TintFilterSlot.STORM_CANOPY,
                            source = stormCanopyBmp,
                            targetWidthPx = bakeSpec.cloudFeatherWidthPx,
                            targetHeightPx = bakeSpec.cloudFeatherHeightPx,
                            applyRightSideMask = recipe.stormCloudRightMask && !cloudPlan.useSaveLayerRightMask,
                        )
                    } else {
                        null
                    }
                    drawConveyorWeatherPlate(
                        bitmap = stormCanopyBmp,
                        alpha = denseAlpha,
                        tintColor = denseTint,
                        durationSec = recipe.stormCloudDurationSec,
                        timeSec = weatherTimeSec + 17.0,
                        isAnimated = animatedWeather,
                        paneBAlphaMultiplier = 0.92f,
                        rightSideMask = recipe.stormCloudRightMask,
                        maskPaint = maskPaint,
                        layerPaint = layerPaint,
                        tintSlot = TintFilterSlot.STORM_CANOPY,
                        scratch = weatherScratch,
                        preFeatheredBitmap = preFeathered,
                        skipSaveLayerRightMask = !cloudPlan.useSaveLayerRightMask && !useSnapshotFullLayers,
                    )
                }

                if (boltFlash > 0.01f || ambientFlash > 0.01f || reactiveFlash > 0.005f) {
                    drawPhotographicLightning(
                        boltBitmap = bitmaps.forkedLightning,
                        boltAlpha = boltFlash,
                        ambientAlpha = ambientFlash,
                        reactiveFlashAlpha = reactiveFlash,
                        offsetXFraction = if (isAnimated) lightningOffsetX else recipe.staticLightningOffsetX,
                        offsetYFraction = if (isAnimated) lightningOffsetY else recipe.staticLightningOffsetY,
                        scale = if (isAnimated) lightningScale else recipe.staticLightningScale,
                        flipX = if (isAnimated) lightningFlipX else recipe.staticLightningFlipX,
                        coreColor = recipe.lightningTintCore,
                        haloColor = recipe.lightningTintHalo,
                        ditherPaint = ditherPaint,
                        scratch = weatherScratch,
                    )
                }

                val lowMistBmp = bitmaps.lowMist
                val drawMistNow = lowMistBmp != null &&
                    overlays.lowMistAlpha > 0.008f &&
                    (useSnapshotFullLayers || cloudPlan.animateLowMist)
                if (drawMistNow) {
                    val mistTint = resolveLowMistTint(isDaytime = isDayVisual, warmEdge = warmEdge)
                    val preFeathered = if (animatedWeather && !useSnapshotFullLayers) {
                        skyFrameCache.getPreFeatheredCloudPlate(
                            slot = TintFilterSlot.LOW_MIST,
                            source = lowMistBmp,
                            targetWidthPx = bakeSpec.cloudFeatherWidthPx,
                            targetHeightPx = bakeSpec.cloudFeatherHeightPx,
                            applyRightSideMask = false,
                        )
                    } else {
                        null
                    }
                    drawConveyorWeatherPlate(
                        bitmap = lowMistBmp,
                        alpha = overlays.lowMistAlpha,
                        tintColor = mistTint,
                        durationSec = recipe.mistDurationSec,
                        timeSec = weatherTimeSec + 29.0,
                        isAnimated = animatedWeather,
                        paneBAlphaMultiplier = 0.90f,
                        rightSideMask = false,
                        maskPaint = maskPaint,
                        layerPaint = layerPaint,
                        tintSlot = TintFilterSlot.LOW_MIST,
                        scratch = weatherScratch,
                        preFeatheredBitmap = preFeathered,
                        skipSaveLayerRightMask = !cloudPlan.useSaveLayerRightMask && !useSnapshotFullLayers,
                    )
                }

                val scaleH = (size.height / 1080f).coerceAtLeast(0.6f)
                val precipFlashMult = 1f + reactiveFlash * 1.5f
                val rainBmp = bitmaps.rainCurtains
                if (rainBmp != null && overlays.rainFarAlpha > 0.008f) {
                    val drawRainBlock: DrawScope.() -> Unit = {
                        val effectiveFar = (overlays.rainFarAlpha * phaseLight.precipMultiplier * precipFlashMult).coerceIn(0f, 1f)
                        val effectiveNear = (overlays.rainNearAlpha * phaseLight.precipMultiplier * precipFlashMult).coerceIn(0f, 1f)
                        if (animatedWeather) {
                            val farSpeedY = recipe.rainFarSpeedYPerSec.coerceAtLeast(120f)
                            val farSpeedX = farSpeedY * tan(recipe.rainSkewDeg * (PI / 180.0)).toFloat()
                            drawParallaxTiledPrecipitation(
                                tile = rainBmp,
                                tileSizePx = 460f * scaleH,
                                speedXPerSec = farSpeedX,
                                speedYPerSec = farSpeedY,
                                skewDeg = recipe.rainSkewDeg,
                                alpha = effectiveFar,
                                timeSec = weatherTimeSec,
                                phaseOffsetX = 0f,
                                phaseOffsetY = 0f,
                                matrix = skewMatrix,
                                colorFilter = phaseLight.precipColorFilter,
                            )
                            val allowNearRain = useSnapshotFullLayers || cloudPlan.enableSecondaryPrecipLayer
                            if (allowNearRain && effectiveNear > 0.008f && recipe.rainNearSpeedYPerSec > 0f) {
                                val nearSpeedY = recipe.rainNearSpeedYPerSec
                                val nearSpeedX = nearSpeedY * tan(recipe.rainSkewDeg * (PI / 180.0)).toFloat()
                                drawParallaxTiledPrecipitation(
                                    tile = rainBmp,
                                    tileSizePx = 700f * scaleH,
                                    speedXPerSec = nearSpeedX,
                                    speedYPerSec = nearSpeedY,
                                    skewDeg = recipe.rainSkewDeg,
                                    alpha = effectiveNear,
                                    timeSec = weatherTimeSec,
                                    phaseOffsetX = 140f,
                                    phaseOffsetY = 90f,
                                    matrix = skewMatrix,
                                    colorFilter = phaseLight.precipColorFilter,
                                )
                            }
                        } else {
                            drawParallaxTiledPrecipitation(
                                tile = rainBmp,
                                tileSizePx = 620f * scaleH,
                                speedXPerSec = 0f,
                                speedYPerSec = 0f,
                                skewDeg = recipe.rainSkewDeg,
                                alpha = effectiveFar,
                                timeSec = 0.0,
                                phaseOffsetX = 48f,
                                phaseOffsetY = 24f,
                                matrix = skewMatrix,
                                edgeFade = true,
                                colorFilter = phaseLight.precipColorFilter,
                            )
                        }
                    }
                    if (recipe.rainRightMask && (useSnapshotFullLayers || cloudPlan.useSaveLayerRightMask)) {
                        drawIntoCanvas { canvas ->
                            val native = canvas.nativeCanvas
                            layerPaint.reset()
                            val saveCount = native.saveLayer(0f, 0f, size.width, size.height, layerPaint)
                            drawRainBlock()
                            maskPaint.reset()
                            maskPaint.isAntiAlias = true
                            maskPaint.isDither = true
                            maskPaint.xfermode = weatherScratch.dstInXfermode
                            maskPaint.shader = weatherScratch.getTransformedRainRightMaskShader(size.width)
                            native.drawRect(0f, 0f, size.width, size.height, maskPaint)
                            maskPaint.shader = null
                            maskPaint.xfermode = null
                            native.restoreToCount(saveCount)
                        }
                    } else {
                        drawRainBlock()
                    }
                }

                val snowBmp = bitmaps.winterSnow
                if (snowBmp != null && overlays.snowFarAlpha > 0.008f) {
                    val effectiveFar = (overlays.snowFarAlpha * phaseLight.snowMultiplier).coerceIn(0f, 1f)
                    val effectiveNear = (overlays.snowNearAlpha * phaseLight.snowMultiplier).coerceIn(0f, 1f)
                    if (animatedWeather) {
                        val swayFar = sin(computePeriodicPhase(weatherTimeSec, 9.0) * 2f * PI.toFloat()) * 26f
                        drawParallaxTiledPrecipitation(
                            tile = snowBmp,
                            tileSizePx = 440f * scaleH,
                            speedXPerSec = -3.2f,
                            speedYPerSec = recipe.snowFarSpeedYPerSec.coerceAtLeast(36f),
                            skewDeg = SNOW_NATURAL_SKEW_DEG,
                            alpha = effectiveFar,
                            timeSec = weatherTimeSec,
                            phaseOffsetX = swayFar,
                            phaseOffsetY = 0f,
                            matrix = skewMatrix,
                            colorFilter = phaseLight.snowColorFilter,
                        )
                        val allowNearSnow = useSnapshotFullLayers || cloudPlan.enableSecondaryPrecipLayer
                        if (allowNearSnow && effectiveNear > 0.008f) {
                            val swayNear = sin(computePeriodicPhase(weatherTimeSec, 6.4) * 2f * PI.toFloat() + 1.2f) * 38f
                            drawParallaxTiledPrecipitation(
                                tile = snowBmp,
                                tileSizePx = 760f * scaleH,
                                speedXPerSec = -5.4f,
                                speedYPerSec = recipe.snowNearSpeedYPerSec.coerceAtLeast(88f),
                                skewDeg = SNOW_NATURAL_SKEW_DEG,
                                alpha = effectiveNear,
                                timeSec = weatherTimeSec,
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
                            alpha = effectiveFar,
                            timeSec = 0.0,
                            phaseOffsetX = 96f,
                            phaseOffsetY = 40f,
                            matrix = skewMatrix,
                            softenCenter = true,
                            colorFilter = phaseLight.snowColorFilter,
                        )
                    }
                }

                if (overlays.hailFarAlpha > 0.008f || overlays.hailNearAlpha > 0.008f) {
                    drawPreallocatedHail(
                        particles = hailParticles,
                        farAlpha = overlays.hailFarAlpha,
                        nearAlpha = if (useSnapshotFullLayers || cloudPlan.enableSecondaryPrecipLayer) overlays.hailNearAlpha else 0f,
                        phaseMultiplier = phaseLight.hailMultiplier,
                        reactiveFlashBoost = reactiveFlash,
                        timeSec = weatherTimeSec,
                        isAnimated = animatedWeather,
                    )
                }
            }

            // CAMINHO 1: Snapshot único pré-composto (Automático <= 2 GB RAM ou Animado pausado atrás de Definições/overlays)
            if (useFullFrameSnapshot) {
                val snapshotKey = SkyPausedSnapshotKey(
                    staticKey = staticKey,
                    isAnimated = isAnimated,
                    frozenTimeDeciSec = if (isAnimated) (timeSec * 10.0).roundToInt() else 0,
                    showReadabilityScrim = showReadabilityScrim,
                    hasLightningFlash = boltFlash > 0.01f || ambientFlash > 0.01f || reactiveFlash > 0.005f,
                    lightningBoltPct = (boltFlash * 100f).roundToInt(),
                    lightningAmbientPct = (ambientFlash * 100f).roundToInt(),
                    lightningReactivePct = (reactiveFlash * 100f).roundToInt(),
                    lightningOffsetXPct = (lightningOffsetX * 100f).roundToInt(),
                    lightningFlipX = lightningFlipX,
                )
                val snapshot = skyFrameCache.getOrBakePausedSnapshot(
                    key = snapshotKey,
                    spec = bakeSpec,
                    density = density,
                    layoutDirection = layoutDirection,
                ) {
                    drawStaticSkyBase(
                        true,
                        true,
                        false,
                        false,
                        false,
                        timeSec,
                        false,
                    )
                    drawDynamicWeatherLayers(isAnimated, timeSec, true)
                    if (showReadabilityScrim) {
                        drawSkyReadabilityScrims(
                            solarElevationDeg = state.solarElevationDeg,
                            condition = state.condition,
                        )
                    }
                }
                if (snapshot != null) {
                    drawImage(
                        image = snapshot,
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(wInt, hInt),
                        blendMode = BlendMode.Src,
                        filterQuality = FilterQuality.Low,
                    )
                } else {
                    drawStaticSkyBase(true, true, false, false, false, timeSec, false)
                    drawDynamicWeatherLayers(isAnimated, timeSec, true)
                }
                return@Canvas
            }

            // CAMINHO 2: Crossfade curto (~1.4s) em tempo real entre dois estados do céu
            if (isTransitioning) {
                drawStaticSkyBase(
                    !isLowRamHardware,
                    true,
                    cloudPlan.foldUpperCloudsToStatic,
                    cloudPlan.foldStormCanopyToStatic,
                    cloudPlan.foldLowMistToStatic,
                    timeSec,
                    true,
                )
                if (isLowRamHardware) {
                    if (state.solarSpec.isVisible) {
                        drawPhotographicSunLayers(
                            spec = state.solarSpec,
                            sunDayBitmap = bitmaps.sunDay,
                            sunGoldenBitmap = bitmaps.sunGolden,
                            phaseLight = phaseLight,
                            timeSec = timeSec,
                            isAnimated = false,
                            ditherPaint = ditherPaint,
                            maskPaint = maskPaint,
                            layerPaint = layerPaint,
                            shaderCache = solarShaderCache,
                        )
                    }
                    if (state.moonAlpha > 0.01f && state.moonPhaseIndex > 0) {
                        drawPhotographicMoonWithOcclusion(
                            xNorm = state.moonX,
                            yNorm = state.moonY,
                            rotationDeg = state.moonRotationDeg,
                            warmth = state.moonWarmth,
                            alpha = state.moonAlpha,
                            illumination = state.moonIllumination,
                            isSouthernHemisphere = state.isSouthernHemisphere,
                            localSkyColor = samplePaletteColorAtY(palette, state.moonY),
                            loadedMoon = bitmaps.moon,
                            timeSec = timeSec,
                            isAnimated = false,
                            ditherPaint = ditherPaint,
                            maskPaint = maskPaint,
                            layerPaint = layerPaint,
                            shaderCache = solarShaderCache,
                            scratch = weatherScratch,
                        )
                    }
                }
                drawDynamicWeatherLayers(true, timeSec, false)
                return@Canvas
            }

            // CAMINHO 3: Regime permanente Animado — 1 blit opaco da textura estática pré-cozida +
            // apenas camadas dinâmicas leves (pré-feathered, sem ComposeShader nem saveLayer em <= 2 GB RAM)
            val bakedStatic = skyFrameCache.getOrBakeStaticSky(
                key = staticKey,
                spec = bakeSpec,
                density = density,
                layoutDirection = layoutDirection,
            ) {
                drawStaticSkyBase(
                    includeCelestialInStatic,
                    includeAtmoTintInStatic,
                    cloudPlan.foldUpperCloudsToStatic,
                    cloudPlan.foldStormCanopyToStatic,
                    cloudPlan.foldLowMistToStatic,
                    0.0,
                    false,
                )
            }
            val breatheScale = if (recipe.clearBreathe && !isLowRamHardware) {
                val breathePhase = computePeriodicPhase(timeSec, 18.0)
                1.0f + 0.014f * (1f - cos(breathePhase * 2f * PI.toFloat()))
            } else {
                1.0f
            }
            if (bakedStatic != null) {
                if (breatheScale > 1.0005f) {
                    withTransform({
                        scale(scaleX = breatheScale, scaleY = breatheScale, pivot = center)
                    }) {
                        drawImage(
                            image = bakedStatic,
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(wInt, hInt),
                            blendMode = BlendMode.Src,
                            filterQuality = FilterQuality.Low,
                        )
                    }
                } else {
                    drawImage(
                        image = bakedStatic,
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(wInt, hInt),
                        blendMode = BlendMode.Src,
                        filterQuality = FilterQuality.Low,
                    )
                }
            } else {
                drawStaticSkyBase(
                    includeCelestialInStatic,
                    includeAtmoTintInStatic,
                    cloudPlan.foldUpperCloudsToStatic,
                    cloudPlan.foldStormCanopyToStatic,
                    cloudPlan.foldLowMistToStatic,
                    timeSec,
                    true,
                )
            }

            if (!includeCelestialInStatic) {
                if (state.starVisibility > 0.01f) {
                    drawMinimalSkyStars(
                        stars = stars,
                        visibility = state.starVisibility,
                        timeSec = timeSec,
                        twinkleEnabled = true,
                    )
                    val meteor = activeShootingStar
                    if (meteor != null) {
                        drawActiveShootingStar(
                            meteor = meteor,
                            timeSec = timeSec,
                            starVisibility = state.starVisibility,
                        )
                    }
                }
                if (state.solarSpec.isVisible) {
                    drawPhotographicSunLayers(
                        spec = state.solarSpec,
                        sunDayBitmap = bitmaps.sunDay,
                        sunGoldenBitmap = bitmaps.sunGolden,
                        phaseLight = phaseLight,
                        timeSec = timeSec,
                        isAnimated = true,
                        ditherPaint = ditherPaint,
                        maskPaint = maskPaint,
                        layerPaint = layerPaint,
                        shaderCache = solarShaderCache,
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
                        timeSec = timeSec,
                        isAnimated = true,
                        ditherPaint = ditherPaint,
                        maskPaint = maskPaint,
                        layerPaint = layerPaint,
                        shaderCache = solarShaderCache,
                        scratch = weatherScratch,
                    )
                }
            }

            if (!includeAtmoTintInStatic) {
                if (overlays.weatherTintAlpha > 0.005f) {
                    drawDitheredLinearTint(
                        topColor = overlays.weatherTintColor,
                        bottomColor = overlays.weatherTintBottomColor,
                        alpha = overlays.weatherTintAlpha,
                        diagonal = state.condition == DomainWeatherCondition.SHOWERS,
                        ditherPaint = ditherPaint,
                        scratch = weatherScratch,
                    )
                }
                val sunBreakEff = (overlays.sunBreakAlpha * phaseLight.sunBreakMultiplier).coerceIn(0f, 0.72f)
                if (sunBreakEff > 0.008f) {
                    val pulse = 1.0f + 0.045f * sin(computePeriodicPhase(timeSec, 14.0) * 2f * PI.toFloat())
                    val sbCenter = Offset(size.width * 0.18f, size.height * 0.42f)
                    val sbRadius = max(size.width * 0.44f, size.height * 0.54f) * pulse
                    val sbCore = if (warmEdge > 0.10f) Color(0xFFFFE0B4) else Color(0xFFF2F8FF)
                    val sbMid = if (warmEdge > 0.10f) Color(0xFFFFB87A) else Color(0xFFBAD4F2)
                    val sbPeak = (0.66f * sunBreakEff).coerceIn(0f, 0.62f)
                    if (sbRadius > 0.5f && sbPeak > 0.004f) {
                        val sbShader = weatherScratch.getTransformedSunBreakShader(
                            core = sbCore,
                            mid = sbMid,
                            cx = sbCenter.x,
                            cy = sbCenter.y,
                            radius = sbRadius,
                        )
                        drawDitheredSolarCorona(
                            center = sbCenter,
                            radius = sbRadius,
                            alpha = sbPeak,
                            shader = sbShader,
                            screenXfermode = weatherScratch.screenXfermode,
                            ditherPaint = ditherPaint,
                        )
                    }
                }
            }

            drawDynamicWeatherLayers(true, timeSec, false)
        }

        // Scrims subtis de legibilidade (no snapshot único já vêm cozidos no Bitmap para zero overdraw)
        if (showReadabilityScrim && !useFullFrameSnapshot) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val isNightNow = astronomy.solarElevationDeg < -4f
                        val isBrightDay = !isNightNow &&
                            effectiveCondition != DomainWeatherCondition.THUNDERSTORM &&
                            effectiveCondition != DomainWeatherCondition.THUNDERSTORM_HAIL &&
                            effectiveCondition != DomainWeatherCondition.HEAVY_RAIN &&
                            effectiveCondition != DomainWeatherCondition.LIGHT_RAIN &&
                            effectiveCondition != DomainWeatherCondition.SHOWERS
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

private fun DrawScope.drawSkyReadabilityScrims(
    solarElevationDeg: Float,
    condition: DomainWeatherCondition,
) {
    val isNightNow = solarElevationDeg < -4f
    val isBrightDay = !isNightNow &&
        condition != DomainWeatherCondition.THUNDERSTORM &&
        condition != DomainWeatherCondition.THUNDERSTORM_HAIL &&
        condition != DomainWeatherCondition.HEAVY_RAIN &&
        condition != DomainWeatherCondition.LIGHT_RAIN &&
        condition != DomainWeatherCondition.SHOWERS
    val topAlpha = resolveTopReadabilityScrimAlpha(
        solarElevationDeg = solarElevationDeg,
        condition = condition,
    )
    val bottomAlpha = when {
        isNightNow -> 0.20f
        isBrightDay || condition == DomainWeatherCondition.FOG -> 0.32f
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
    drawRect(brush = topBrush)
    drawRect(brush = bottomBrush)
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
            hailFarAlpha = lerpFloat(oA.hailFarAlpha, oB.hailFarAlpha, f),
            hailNearAlpha = lerpFloat(oA.hailNearAlpha, oB.hailNearAlpha, f),
            sunBreakAlpha = lerpFloat(oA.sunBreakAlpha, oB.sunBreakAlpha, f),
            staticLightningBoltAlpha = lerpFloat(oA.staticLightningBoltAlpha, oB.staticLightningBoltAlpha, f),
            staticLightningAmbientAlpha = lerpFloat(oA.staticLightningAmbientAlpha, oB.staticLightningAmbientAlpha, f),
            weatherTintColor = lerp(oA.weatherTintColor, oB.weatherTintColor, f),
            weatherTintBottomColor = lerp(oA.weatherTintBottomColor, oB.weatherTintBottomColor, f),
            weatherTintAlpha = lerpFloat(oA.weatherTintAlpha, oB.weatherTintAlpha, f),
        ),
        condition = if (f < 0.5f) a.condition else b.condition,
        horizonGlowX = lerpFloat(a.horizonGlowX, b.horizonGlowX, f),
    )
}

private fun CoreWeatherCondition.toDomainCondition(): DomainWeatherCondition = when (this) {
    CoreWeatherCondition.CLEAR -> DomainWeatherCondition.CLEAR
    CoreWeatherCondition.PARTLY_CLOUDY -> DomainWeatherCondition.PARTLY_CLOUDY
    CoreWeatherCondition.CLOUDY -> DomainWeatherCondition.OVERCAST
    CoreWeatherCondition.FOG -> DomainWeatherCondition.FOG
    CoreWeatherCondition.RAIN -> DomainWeatherCondition.LIGHT_RAIN
    CoreWeatherCondition.SNOW -> DomainWeatherCondition.SNOW
    CoreWeatherCondition.STORM -> DomainWeatherCondition.THUNDERSTORM
}

internal fun resolveMinimalStarVisibility(
    isNight: Boolean,
    condition: DomainWeatherCondition,
): Float = when {
    !isNight -> 0f
    condition == DomainWeatherCondition.CLEAR -> 1f
    condition == DomainWeatherCondition.PARTLY_CLOUDY -> 0.78f
    else -> 0f
}

internal fun resolveContinuousStarVisibility(
    solarElevationDeg: Float,
    condition: DomainWeatherCondition,
): Float {
    val conditionFactor = when (condition) {
        DomainWeatherCondition.CLEAR -> 1f
        DomainWeatherCondition.PARTLY_CLOUDY -> 0.78f
        else -> 0f
    }
    if (conditionFactor <= 0f) return 0f
    val darkness = smoothstep(-4.0f, -12.0f, solarElevationDeg)
    return (darkness * conditionFactor).coerceIn(0f, 1f)
}

internal fun defaultCloudCoverFor(condition: DomainWeatherCondition): Int = when (condition) {
    DomainWeatherCondition.CLEAR -> 8
    DomainWeatherCondition.PARTLY_CLOUDY -> 45
    DomainWeatherCondition.SHOWERS -> 70
    DomainWeatherCondition.OVERCAST -> 88
    DomainWeatherCondition.FOG -> 75
    DomainWeatherCondition.LIGHT_RAIN -> 88
    DomainWeatherCondition.HEAVY_RAIN -> 95
    DomainWeatherCondition.SNOW -> 88
    DomainWeatherCondition.THUNDERSTORM -> 96
    DomainWeatherCondition.THUNDERSTORM_HAIL -> 98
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
        DomainWeatherCondition.OVERCAST -> {
            val mix = (0.70f + (cloudCoverPercent / 100f) * 0.24f).coerceIn(0.74f, 0.94f)
            lerpPalette(clearBase, overcastTarget, mix)
        }
        DomainWeatherCondition.SHOWERS -> lerpPalette(clearBase, rainTarget, 0.62f)
        DomainWeatherCondition.LIGHT_RAIN -> lerpPalette(overcastTarget, rainTarget, 0.72f)
        DomainWeatherCondition.HEAVY_RAIN -> lerpPalette(overcastTarget, rainTarget, 0.95f)
        DomainWeatherCondition.THUNDERSTORM,
        DomainWeatherCondition.THUNDERSTORM_HAIL,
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
    // Leve realce prateado-azulado de luar em PARTLY_CLOUDY durante Noite / Alvorada
    !isDaytime && isPartly -> Color(0xFF9BB8DC)
    isDaytime && warmEdge > 0.05f && isPartly -> lerp(Color.White, Color(0xFFFFCBA0), (warmEdge * 1.25f).coerceIn(0f, 0.85f))
    !isDaytime -> Color(0xFF566B92)
    !isPartly -> Color(0xFFD6DCE5)
    else -> Color.White
}

private fun resolveDenseCloudsTint(
    isDaytime: Boolean,
    warmEdge: Float,
    isStorm: Boolean,
    isHailStorm: Boolean = false,
    flashBoost: Float,
): Color {
    val base = when {
        !isDaytime -> when {
            isHailStorm -> Color(0xFF3E6476)
            isStorm -> Color(0xFF4E6288)
            else -> Color(0xFF5A6F96)
        }
        warmEdge > 0.06f -> {
            val warmTarget = when {
                isHailStorm -> Color(0xFF8CA6AD)
                isStorm -> Color(0xFFB5A3A6)
                else -> Color(0xFFD2BBB2)
            }
            lerp(if (isStorm) Color(0xFFC2CAD6) else Color(0xFFD4DCE6), warmTarget, (warmEdge * 1.1f).coerceIn(0f, 0.72f))
        }
        else -> when {
            isHailStorm -> Color(0xFF99B8C2)
            isStorm -> Color(0xFFBCC4D2)
            else -> Color(0xFFD4DCE6)
        }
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
        filterQuality = FilterQuality.Low,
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
    ditherPaint: android.graphics.Paint,
    scratch: WeatherDrawScratch,
) {
    if (dawnAlpha > 0.004f) {
        val cx = 0f
        val cy = size.height * 0.88f
        val radius = max(size.width * 0.58f, size.height * 0.72f)
        val peak = (0.88f * dawnAlpha).coerceIn(0f, 0.60f)
        if (radius > 0.5f && peak > 0.004f) {
            drawDitheredSolarCorona(
                center = Offset(cx, cy),
                radius = radius,
                alpha = peak,
                shader = scratch.getTransformedDawnEdgeShader(cx, cy, radius),
                screenXfermode = scratch.screenXfermode,
                ditherPaint = ditherPaint,
            )
        }
    }
    if (sunsetAlpha > 0.004f) {
        val cx = size.width
        val cy = size.height * 0.88f
        val radius = max(size.width * 0.60f, size.height * 0.74f)
        val peak = (0.90f * sunsetAlpha).coerceIn(0f, 0.60f)
        if (radius > 0.5f && peak > 0.004f) {
            drawDitheredSolarCorona(
                center = Offset(cx, cy),
                radius = radius,
                alpha = peak,
                shader = scratch.getTransformedSunsetEdgeShader(cx, cy, radius),
                screenXfermode = scratch.screenXfermode,
                ditherPaint = ditherPaint,
            )
        }
    }
}

private fun DrawScope.drawPhotographicSunLayers(
    spec: SolarWindowSpec,
    sunDayBitmap: ImageBitmap?,
    sunGoldenBitmap: ImageBitmap?,
    phaseLight: PhaseLightCalibration,
    timeSec: Double,
    isAnimated: Boolean,
    ditherPaint: android.graphics.Paint,
    maskPaint: android.graphics.Paint,
    layerPaint: android.graphics.Paint,
    shaderCache: SolarCoronaShaderCache,
) {
    val center = Offset(spec.xNorm * size.width, spec.yNorm * size.height)
    val refScale = (size.height / 1080f).coerceAtLeast(0.55f)
    val gw = spec.goldenWeight.coerceIn(0f, 1f)

    // Dupla corona atmosférica DSLR puramente circular (isDither = true, decaimento exponencial
    // suave 0.00 -> 1.0, 0.15 -> 0.55, 0.35 -> 0.22, 0.62 -> 0.06, 1.00 -> 0.0, zero alocações/frame)
    val pulse = resolveSolarAtmospherePulse(timeSec = timeSec, isAnimated = isAnimated)
    val coronaBase = (spec.edgeFade * spec.haloVisibility * phaseLight.coronaMultiplier).coerceIn(0f, 0.96f)
    if (coronaBase > 0.005f) {
        // Difusão atmosférica exterior ampla (respiração lenta dessincronizada ~16.2s + leve variação de calor)
        val radiusOuter = resolveSunHaloRadiusPx(
            refScale = refScale,
            elevationNorm = spec.elevationNorm,
        ) * pulse.outerScale
        val alphaOuter = (0.26f * coronaBase * pulse.outerAlphaMult).coerceIn(0f, 0.34f)
        if (radiusOuter > 0.5f && alphaOuter > 0.004f) {
            val outerShader = shaderCache.getTransformedOuterCoronaShader(
                baseColor = phaseLight.coronaColorB,
                warmColor = phaseLight.coronaOuterWarmColor,
                warmthFactor = pulse.outerWarmth,
                centerX = center.x,
                centerY = center.y,
                radius = radiusOuter,
            )
            drawDitheredSolarCorona(
                center = center,
                radius = radiusOuter,
                alpha = alphaOuter,
                shader = outerShader,
                screenXfermode = shaderCache.screenXfermode,
                ditherPaint = ditherPaint,
            )
        }

        // Corona interior quente (branco-dourado de dia / âmbar nas horas douradas, pulso lento ~10.2s)
        val radiusInner = SUN_INNER_CORONA_BASE_RADIUS_PX * refScale *
            (1.16f - spec.elevationNorm * 0.22f) * pulse.innerScale
        val alphaInner = (0.52f * coronaBase * pulse.innerAlphaMult).coerceIn(0f, 0.62f)
        if (radiusInner > 0.5f && alphaInner > 0.004f) {
            val innerShader = shaderCache.getTransformedInnerCoronaShader(
                color = phaseLight.coronaColorA,
                centerX = center.x,
                centerY = center.y,
                radius = radiusInner,
            )
            drawDitheredSolarCorona(
                center = center,
                radius = radiusInner,
                alpha = alphaInner,
                shader = innerShader,
                screenXfermode = shaderCache.screenXfermode,
                ditherPaint = ditherPaint,
            )
        }
    }

    val discVis = (spec.edgeFade * spec.discVisibility).coerceIn(0f, 1f)
    if (discVis <= 0.005f) return

    // Sprites fotográficos do Sol na mesma escala do protetor de ecrã (disco grande e luminoso)
    val sunScale = resolveSunDiscScale(spec.elevationNorm)
    val dayAlpha = (spec.dayWeight * discVis * SUN_DAY_SPRITE_ALPHA).coerceIn(0f, 1f)
    if (sunDayBitmap != null && dayAlpha > 0.005f) {
        drawCircularMaskedCelestialSprite(
            bitmap = sunDayBitmap,
            center = center,
            sidePx = SUN_DAY_BASE_SIDE_PX * refScale * sunScale,
            alpha = dayAlpha,
            isMoon = false,
            maskPaint = maskPaint,
            layerPaint = layerPaint,
            maskSlot = CelestialMaskSlot.SUN_DAY,
            shaderCache = shaderCache,
        )
    }
    val goldenAlpha = (spec.goldenWeight * discVis * SUN_GOLDEN_SPRITE_ALPHA).coerceIn(0f, 1f)
    if (sunGoldenBitmap != null && goldenAlpha > 0.005f) {
        drawCircularMaskedCelestialSprite(
            bitmap = sunGoldenBitmap,
            center = center,
            sidePx = SUN_GOLDEN_BASE_SIDE_PX * refScale * sunScale,
            alpha = goldenAlpha,
            isMoon = false,
            maskPaint = maskPaint,
            layerPaint = layerPaint,
            maskSlot = CelestialMaskSlot.SUN_GOLDEN,
            shaderCache = shaderCache,
        )
    }

    // Núcleo solar incandescente na mesma escala do protetor de ecrã (isDither = true)
    val coreScale = resolveSunCoreScale(spec.elevationNorm)
    val coreRadius = SUN_CORE_BASE_RADIUS_PX * refScale * coreScale
    if (coreRadius > 0.5f) {
        val coreShader = shaderCache.getTransformedCoreShader(
            goldenWeight = gw,
            centerX = center.x,
            centerY = center.y,
            radius = coreRadius,
        )
        drawDitheredSolarCorona(
            center = center,
            radius = coreRadius,
            alpha = discVis,
            shader = coreShader,
            screenXfermode = shaderCache.screenXfermode,
            ditherPaint = ditherPaint,
        )
    }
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
        DomainWeatherCondition.OVERCAST -> Color(0xFFF4F8FF)
        DomainWeatherCondition.SNOW -> Color(0xFFEBF4FF)
        DomainWeatherCondition.LIGHT_RAIN,
        DomainWeatherCondition.HEAVY_RAIN,
        DomainWeatherCondition.SHOWERS,
        -> Color(0xFFDAE4F2)
        else -> Color(0xFFFFF8E8)
    }
    val midColor = when (condition) {
        DomainWeatherCondition.SNOW -> Color(0xFFC8DEF8)
        DomainWeatherCondition.LIGHT_RAIN,
        DomainWeatherCondition.HEAVY_RAIN,
        DomainWeatherCondition.SHOWERS,
        -> Color(0xFFAFC2DA)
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
    timeSec: Double,
    isAnimated: Boolean,
    ditherPaint: android.graphics.Paint,
    maskPaint: android.graphics.Paint,
    layerPaint: android.graphics.Paint,
    shaderCache: SolarCoronaShaderCache,
    scratch: WeatherDrawScratch,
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

    // 2. Luar atmosférico frio com respiração suave (~14s em Animado, zero alocações/frame)
    val moonPulse = if (isAnimated) sin(computePeriodicPhase(timeSec, 14.5) * 2f * PI.toFloat()) else 0f
    val haloScale = (loadedMoon?.haloScale ?: 1f) * (1.0f + 0.055f * moonPulse)
    val haloShiftX = (orientation.effectiveHaloXFraction - 0.50f) * spriteSizePx * 0.45f
    val haloCenter = Offset(center.x + haloShiftX, center.y)
    val glowRadius = resolveMoonHaloRadiusPx(spriteSizePx, haloScale)
    val glowPeak = resolveMoonHaloPeakAlpha(
        moonAlpha = alpha,
        illumination = illumination,
        pulse = 0.14f * moonPulse,
    )
    if (glowRadius > 0.5f && glowPeak > 0.004f) {
        drawDitheredSolarCorona(
            center = haloCenter,
            radius = glowRadius,
            alpha = glowPeak,
            shader = scratch.getTransformedMoonHaloShader(haloCenter.x, haloCenter.y, glowRadius),
            screenXfermode = scratch.screenXfermode,
            ditherPaint = ditherPaint,
        )
    }

    // 3. Sprite fotográfico real da fase lunar com máscara radial circular limpa (zero bordas quadradas)
    if (loadedMoon != null) {
        val moonTintColor = if (warmth > 0.04f) {
            lerp(Color.White, Color(0xFFFFE1B8), warmth * 0.42f)
        } else {
            null
        }
        val moonTint = moonTintColor?.let { scratch.getModulateColorFilter(TintFilterSlot.MOON, it) }
        val moonNativeTint = moonTintColor?.let { scratch.getNativeMultiplyColorFilter(TintFilterSlot.MOON, it) }
        withTransform({
            rotate(degrees = orientation.effectiveRotationDeg, pivot = center)
            if (orientation.flipHorizontal) {
                scale(scaleX = -1f, scaleY = 1f, pivot = center)
            }
        }) {
            drawCircularMaskedCelestialSprite(
                bitmap = loadedMoon.image,
                center = center,
                sidePx = spriteSizePx,
                alpha = alpha.coerceIn(0f, 1f),
                isMoon = true,
                colorFilter = moonTint,
                nativeColorFilter = moonNativeTint,
                maskPaint = maskPaint,
                layerPaint = layerPaint,
                maskSlot = CelestialMaskSlot.MOON,
                shaderCache = shaderCache,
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
        filterQuality = FilterQuality.Low,
    )
}

internal fun DrawScope.drawPhotographicLightning(
    boltBitmap: ImageBitmap?,
    boltAlpha: Float,
    ambientAlpha: Float,
    reactiveFlashAlpha: Float = 0f,
    offsetXFraction: Float,
    offsetYFraction: Float = 0f,
    scale: Float = 1.14f,
    flipX: Boolean,
    coreColor: Color = Color(0xFFC6E2FF),
    haloColor: Color = Color(0xFF84B2FA),
    ditherPaint: android.graphics.Paint? = null,
    scratch: WeatherDrawScratch? = null,
) {
    // Clarão reativo subtil (0.08–0.16) que ilumina brevemente nuvens e precipitação
    val clampedReactive = reactiveFlashAlpha.coerceIn(0f, 0.18f)
    if (clampedReactive > 0.004f) {
        val rCx = size.width * (0.50f + offsetXFraction * 0.5f)
        val rCy = size.height * 0.24f
        val rRadius = max(size.width * 0.85f, size.height * 0.72f)
        if (ditherPaint != null && scratch != null && rRadius > 0.5f) {
            drawDitheredScreenRectGlow(
                width = size.width,
                height = size.height,
                alpha = clampedReactive,
                shader = scratch.getTransformedLightningReactiveShader(coreColor, haloColor, rCx, rCy, rRadius),
                screenXfermode = scratch.screenXfermode,
                ditherPaint = ditherPaint,
            )
        } else {
            drawRect(
                brush = Brush.radialGradient(
                    0.00f to coreColor.copy(alpha = clampedReactive),
                    0.54f to haloColor.copy(alpha = clampedReactive * 0.46f),
                    0.88f to Color.Transparent,
                    center = Offset(rCx, rCy),
                    radius = rRadius,
                ),
                blendMode = BlendMode.Screen,
            )
        }
    }

    val clampedAmbient = ambientAlpha.coerceIn(0f, 1f)
    if (clampedAmbient > 0.01f) {
        val glowCenterX = (0.50f + offsetXFraction * 0.9f).coerceIn(0.18f, 0.82f) * size.width
        val glowCenterY = size.height * 0.28f
        val glowRadius = size.width * 0.48f
        val glowPeak = (clampedAmbient * 0.56f).coerceIn(0f, 0.58f)
        if (ditherPaint != null && scratch != null && glowRadius > 0.5f) {
            drawDitheredScreenRectGlow(
                width = size.width,
                height = size.height * 0.78f,
                alpha = glowPeak,
                shader = scratch.getTransformedLightningAmbientShader(coreColor, haloColor, glowCenterX, glowCenterY, glowRadius),
                screenXfermode = scratch.screenXfermode,
                ditherPaint = ditherPaint,
            )
        } else {
            drawRect(
                brush = Brush.radialGradient(
                    0.00f to coreColor.copy(alpha = glowPeak),
                    0.44f to haloColor.copy(alpha = (clampedAmbient * 0.24f).coerceIn(0f, 0.28f)),
                    0.74f to Color.Transparent,
                    center = Offset(glowCenterX, glowCenterY),
                    radius = glowRadius,
                ),
                size = Size(size.width, size.height * 0.78f),
                blendMode = BlendMode.Screen,
            )
        }
    }

    val clampedBolt = boltAlpha.coerceIn(0f, 1f)
    if (boltBitmap == null || clampedBolt <= 0.01f) return

    val clampedScale = scale.coerceIn(0.90f, 1.24f)
    val dstW = ceil(size.width * clampedScale).toInt().coerceAtLeast(1)
    val dstH = ceil(size.height * clampedScale).toInt().coerceAtLeast(1)
    val left = (((size.width - dstW) * 0.5f) + (offsetXFraction * size.width)).roundToInt()
    val top = (((size.height - dstH) * 0.5f) + (offsetYFraction * size.height)).roundToInt()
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
                blendMode = BlendMode.Screen,
                filterQuality = FilterQuality.Low,
            )
        }
    } else {
        drawImage(
            image = boltBitmap,
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(dstW, dstH),
            alpha = clampedBolt,
            blendMode = BlendMode.Screen,
            filterQuality = FilterQuality.Low,
        )
    }
}

/**
 * Desenha precipitação contínua em *tiling* repetido com inclinação progressiva e color grading
 * por fase, reutilizando [matrix] pré-alocada sem alocações por frame.
 */
internal fun DrawScope.drawParallaxTiledPrecipitation(
    tile: ImageBitmap,
    tileSizePx: Float,
    speedXPerSec: Float,
    speedYPerSec: Float,
    skewDeg: Float,
    alpha: Float,
    timeSec: Double,
    phaseOffsetX: Float,
    phaseOffsetY: Float,
    matrix: Matrix,
    edgeFade: Boolean = false,
    softenCenter: Boolean = false,
    colorFilter: ColorFilter? = null,
) {
    val clampedAlpha = alpha.coerceIn(0f, 1f)
    if (clampedAlpha <= 0.005f || tileSizePx < 32f || size.width <= 0f || size.height <= 0f) return

    val tileSide = tileSizePx.roundToInt().coerceAtLeast(32)
    val tileSideD = tileSide.toDouble()
    val wrappedX = (((phaseOffsetX.toDouble() + timeSec * speedXPerSec.toDouble()) % tileSideD) + tileSideD) % tileSideD
    val wrappedY = (((phaseOffsetY.toDouble() + timeSec * speedYPerSec.toDouble()) % tileSideD) + tileSideD) % tileSideD
    val startX = (wrappedX - tileSideD).toFloat() - tileSide
    val startY = (wrappedY - tileSideD).toFloat() - tileSide
    val endX = size.width + tileSide
    val endY = size.height + tileSide

    val skewTan = tan(skewDeg * (PI / 180.0)).toFloat()
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val padScale = 1.14f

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
                    colorFilter = colorFilter,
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
    timeSec: Double,
    twinkleEnabled: Boolean,
) {
    val w = size.width
    val h = size.height
    for (i in stars.indices) {
        val star = stars[i]
        val horizonFade = 1f - ((star.yFraction - 0.44f) / 0.36f).coerceIn(0f, 1f)
        if (horizonFade <= 0.02f) continue
        val twinkle = if (twinkleEnabled) {
            val angle = ((timeSec * star.twinkleSpeed.toDouble() + star.twinklePhase.toDouble()) % (2.0 * PI))
            0.76f + 0.24f * sin(angle).toFloat()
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
    // ~56 estrelas finas (34 em modo ultraLight estático) com 3 temperaturas de cor orgânicas
    val count = if (ultraLight) 34 else 56
    val rng = Random(7331)
    return List(count) { idx ->
        val colorRoll = rng.nextFloat()
        val tint = when {
            colorRoll < 0.30f -> Color(0xFFD8E8FF) // branco-azulado (~30%)
            colorRoll > 0.82f -> Color(0xFFFFF0D6) // leve branco-âmbar (~18%)
            else -> Color(0xFFF8FAFC)              // branco-neutro (~52%)
        }
        val radius = 0.80f + rng.nextFloat().pow(1.55f) * 1.20f
        SkyStar(
            xFraction = 0.03f + rng.nextFloat() * 0.94f,
            yFraction = 0.03f + rng.nextFloat().pow(1.22f) * 0.60f,
            radiusDp = radius,
            baseAlpha = 0.36f + rng.nextFloat() * 0.52f,
            twinkleSpeed = 0.90f + rng.nextFloat() * 1.55f,
            twinklePhase = rng.nextFloat() * (2f * PI.toFloat()),
            color = tint,
            hasSoftHalo = radius >= 1.52f || idx % 9 == 0,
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
