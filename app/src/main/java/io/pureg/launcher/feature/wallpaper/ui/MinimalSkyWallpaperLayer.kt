package io.pureg.launcher.feature.wallpaper.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.wallpaper.WeatherCondition as CoreWeatherCondition
import io.pureg.launcher.feature.wallpaper.domain.CelestialPositionCalculator
import io.pureg.launcher.feature.wallpaper.domain.CelestialStage
import io.pureg.launcher.feature.wallpaper.domain.CelestialState
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.MoonPhaseCalculator
import io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition as DomainWeatherCondition
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.glass.rememberAntiBandingNoiseBrush
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import java.time.Instant
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

private const val MINIMAL_SKY_ULTRA_LIGHT_FRAME_NANOS = 40_000_000L // ~25 fps em modo ultraLight
private const val UNIT_CLOUD_BRUSH_RADIUS = 100f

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

internal data class CloudPuffSpec(
    val offsetXFraction: Float,
    val offsetYFraction: Float,
    val radiusXFraction: Float,
    val radiusYFraction: Float,
    val alphaScale: Float,
    val useShadeTone: Boolean,
)

internal data class SkyCloudSpec(
    val startXFraction: Float,
    val yFraction: Float,
    val speedPerSec: Float,
    val baseAlpha: Float,
    val layerIndex: Int,
    val puffs: List<CloudPuffSpec>,
)

private data class SkyRainStreak(
    val xFraction: Float,
    val yOffset: Float,
    val lengthFraction: Float,
    val speedPerSec: Float,
    val strokeDp: Float,
    val alpha: Float,
    val slantRatio: Float,
)

private data class SkySnowFlake(
    val xFraction: Float,
    val yOffset: Float,
    val radiusDp: Float,
    val speedPerSec: Float,
    val driftAmplitudeFraction: Float,
    val driftFreqRad: Float,
    val phaseRad: Float,
    val alpha: Float,
)

private class MinimalMoonPathCache {
    var cx: Float = Float.NaN
    var cy: Float = Float.NaN
    var r: Float = Float.NaN
    var phaseAngleRad: Double = Double.NaN
    val path: Path = Path()
}

/**
 * Camada de fundo **Céu Minimalista** (`MINIMAL_SKY`) 100% procedimental em código
 * (sem imagens nem máscaras), reutilizando o estado meteorológico e astronómico real
 * do launcher ([WeatherState], [DayPeriod], [ResolvedWallpaperScene.celestial] e `ultraLight`):
 *
 * - Gradiente atmosférico multi-stop com anti-banding/dithering suave e brilho difuso
 *   junto ao horizonte inferior para profundidade em TVs 4K;
 * - Sol real (núcleo branco puro `#FFFFFF` e halo suave em `BlendMode.Screen` de dia;
 *   tons dourados suaves apenas em `SUNRISE`/`SUNSET`) e Lua real respeitando a fase lunar;
 * - Campo discreto de estrelas em noites limpas ou parcialmente nubladas;
 * - Nuvens translúcidas em camadas com deriva lenta adaptadas à cobertura de nuvens;
 * - Precipitação e atmosfera (chuva inclinada, clarão breve no topo em trovoada,
 *   neve com deriva lenta e névoa subtil em nevoeiro);
 * - Scrim discreto de legibilidade atrás do relógio e da fila de apps em baixo.
 */
@Composable
fun MinimalSkyWallpaperLayer(
    weatherState: WeatherState,
    dayPeriod: DayPeriod,
    scene: ResolvedWallpaperScene? = null,
    extraScrimAlpha: Float = 0f,
    extraScrimAlphaProvider: (() -> Float)? = null,
    showReadabilityScrim: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val profile = LocalPerformanceProfile.current
    val ultraLight = profile.ultraLightActive
    val scheme = LocalPureGVisualScheme.current
    val noiseBrush = rememberAntiBandingNoiseBrush()

    val effectivePeriod = scene?.period ?: dayPeriod
    val effectiveCondition = scene?.condition ?: weatherState.condition.toDomainCondition()
    val effectiveCloudCover = (
        scene?.cloudCoverPercent
            ?: weatherState.cloudCoverPercent
            ?: defaultCloudCoverFor(effectiveCondition)
        ).coerceIn(0, 100)

    val celestial = scene?.celestial ?: remember(effectivePeriod, effectiveCondition, effectiveCloudCover) {
        buildFallbackCelestialState(
            period = effectivePeriod,
            condition = effectiveCondition,
            cloudCoverPercent = effectiveCloudCover,
        )
    }

    val palette = remember(effectivePeriod, effectiveCondition, effectiveCloudCover) {
        resolveSkyPalette(
            period = effectivePeriod,
            condition = effectiveCondition,
            cloudCoverPercent = effectiveCloudCover,
        )
    }

    val isNight = effectivePeriod == DayPeriod.NIGHT
    val isStorm = scene?.isStormActive ?: effectiveCondition.isStorm
    val hasRain = effectiveCondition == DomainWeatherCondition.RAIN ||
        effectiveCondition == DomainWeatherCondition.STORM_WET
    val hasSnow = effectiveCondition == DomainWeatherCondition.SNOW
    val hasFog = effectiveCondition == DomainWeatherCondition.FOG

    val starVisibility = resolveMinimalStarVisibility(
        isNight = isNight,
        condition = effectiveCondition,
    )

    val stars = remember(ultraLight) { buildSkyStars(ultraLight) }
    val clouds = remember(effectiveCondition, effectiveCloudCover, ultraLight) {
        buildSkyClouds(
            condition = effectiveCondition,
            cloudCoverPercent = effectiveCloudCover,
            ultraLight = ultraLight,
        )
    }
    val rainStreaks = remember(effectiveCondition, ultraLight) {
        if (effectiveCondition == DomainWeatherCondition.RAIN ||
            effectiveCondition == DomainWeatherCondition.STORM_WET
        ) {
            buildMinimalRainStreaks(
                isStorm = effectiveCondition == DomainWeatherCondition.STORM_WET,
                ultraLight = ultraLight,
            )
        } else {
            emptyList()
        }
    }
    val snowFlakes = remember(effectiveCondition, ultraLight) {
        if (effectiveCondition == DomainWeatherCondition.SNOW) {
            buildMinimalSnowFlakes(ultraLight)
        } else {
            emptyList()
        }
    }

    // Relógio de animação pausado em background e desligado em modo ultraLight quando o céu está estático.
    val needsContinuousClock = hasRain || hasSnow || hasFog ||
        (!ultraLight && (clouds.isNotEmpty() || starVisibility > 0f))
    val lifecycleOwner = LocalLifecycleOwner.current
    var elapsedSeconds by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(needsContinuousClock, ultraLight, lifecycleOwner) {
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
                    } else if (!ultraLight || (frameNanos - lastEmitNanos) >= MINIMAL_SKY_ULTRA_LIGHT_FRAME_NANOS) {
                        val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                        elapsedSeconds = (elapsedSeconds + dt) % 7200f
                        lastNanos = frameNanos
                        lastEmitNanos = frameNanos
                    }
                }
            }
        }
    }

    // Clarão breve no topo do céu em trovoada (BlendMode.Screen), pausado em background.
    val stormFlashAlpha = remember { Animatable(0f) }
    var stormFlashX by remember { mutableFloatStateOf(0.54f) }

    LaunchedEffect(isStorm, ultraLight, lifecycleOwner) {
        if (!isStorm) {
            stormFlashAlpha.snapTo(0f)
            return@LaunchedEffect
        }
        val peakAlpha = if (ultraLight) 0.24f else 0.42f
        val rng = Random(5107)
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val waitMs = if (ultraLight) {
                    rng.nextLong(9_000L, 16_000L)
                } else {
                    rng.nextLong(5_500L, 11_500L)
                }
                delay(waitMs)
                stormFlashX = 0.18f + rng.nextFloat() * 0.64f
                stormFlashAlpha.animateTo(peakAlpha, animationSpec = tween(durationMillis = 55))
                stormFlashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 260))
                if (!ultraLight && rng.nextFloat() < 0.38f) {
                    delay(105L)
                    stormFlashAlpha.animateTo(peakAlpha * 0.65f, animationSpec = tween(durationMillis = 45))
                    stormFlashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 310))
                }
            }
        }
    }

    val sunPos = remember(celestial.sun, effectivePeriod, effectiveCondition) {
        resolveMinimalSunVisual(
            sun = celestial.sun,
            period = effectivePeriod,
            condition = effectiveCondition,
        )
    }
    val moonPos = remember(celestial.moon, effectivePeriod, effectiveCondition) {
        resolveMinimalMoonVisual(
            moon = celestial.moon,
            period = effectivePeriod,
            condition = effectiveCondition,
        )
    }
    val horizonGlowX = when {
        !isNight -> sunPos.xNorm
        moonPos.isVisible -> moonPos.xNorm
        else -> 0.50f
    }

    val moonPathCache = remember { MinimalMoonPathCache() }
    val readabilityScrimColor = scheme.readabilityScrim
    val isGlassDay = scheme.profile.isGlass && scheme.isDay

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.stop0),
    ) {
        // 1. Gradiente atmosférico multi-stop + brilho difuso de horizonte + anti-banding (0 alocações por frame)
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val skyGradient = Brush.verticalGradient(
                        0.00f to palette.stop0,
                        0.24f to palette.stop1,
                        0.52f to palette.stop2,
                        0.78f to palette.stop3,
                        1.00f to palette.stop4,
                    )

                    val horizonCenter = Offset(
                        x = size.width * horizonGlowX.coerceIn(0.15f, 0.85f),
                        y = size.height * 1.08f,
                    )
                    val horizonRadius = max(size.width * 0.72f, size.height * 0.88f)
                    val horizonPeak = palette.horizonGlowAlpha.coerceIn(0f, 0.45f)
                    val horizonBrush = if (horizonPeak > 0.005f) {
                        Brush.radialGradient(
                            0.00f to palette.horizonGlow.copy(alpha = horizonPeak),
                            0.32f to palette.horizonGlow.copy(alpha = horizonPeak * 0.54f),
                            0.66f to palette.horizonGlow.copy(alpha = horizonPeak * 0.16f),
                            1.00f to Color.Transparent,
                            center = horizonCenter,
                            radius = horizonRadius,
                        )
                    } else {
                        null
                    }

                    // Suave banda de claridade no horizonte inteiro para dar escala cinematográfica em 4K
                    val horizonBandAlpha = (horizonPeak * 0.42f).coerceIn(0f, 0.18f)
                    val horizonBandBrush = if (horizonBandAlpha > 0.004f) {
                        Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.60f to palette.horizonGlow.copy(alpha = horizonBandAlpha * 0.35f),
                            1.00f to palette.horizonGlow.copy(alpha = horizonBandAlpha),
                            startY = size.height * 0.62f,
                            endY = size.height,
                        )
                    } else {
                        null
                    }

                    onDrawBehind {
                        drawRect(brush = skyGradient)
                        if (horizonBandBrush != null) {
                            drawRect(brush = horizonBandBrush, blendMode = BlendMode.Screen)
                        }
                        if (horizonBrush != null) {
                            drawRect(brush = horizonBrush, blendMode = BlendMode.Screen)
                        }
                        if (noiseBrush != null) {
                            drawRect(brush = noiseBrush)
                        }
                    }
                },
        )

        // 2. Estrelas + Sol/Lua + Nuvens em camadas + Precipitação/Nevoeiro/Trovoada
        // Brushes unitários de nuvens cacheados por paleta para 0 alocações por frame.
        val cloudLitUnitBrush = remember(palette.cloudLitColor) {
            Brush.radialGradient(
                0.00f to palette.cloudLitColor.copy(alpha = 0.92f),
                0.38f to palette.cloudLitColor.copy(alpha = 0.62f),
                0.70f to palette.cloudLitColor.copy(alpha = 0.22f),
                1.00f to Color.Transparent,
                center = Offset.Zero,
                radius = UNIT_CLOUD_BRUSH_RADIUS,
            )
        }
        val cloudShadeUnitBrush = remember(palette.cloudShadeColor) {
            Brush.radialGradient(
                0.00f to palette.cloudShadeColor.copy(alpha = 0.88f),
                0.42f to palette.cloudShadeColor.copy(alpha = 0.56f),
                0.74f to palette.cloudShadeColor.copy(alpha = 0.18f),
                1.00f to Color.Transparent,
                center = Offset.Zero,
                radius = UNIT_CLOUD_BRUSH_RADIUS,
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val timeSec = elapsedSeconds

            // 2a. Estrelas à noite (apenas limpo / parcialmente nublado)
            if (starVisibility > 0.01f) {
                drawMinimalSkyStars(
                    stars = stars,
                    visibility = starVisibility,
                    timeSec = timeSec,
                    twinkleEnabled = !ultraLight,
                )
            }

            // 2b. Camada de nuvens distantes (atrás do astro ou subtilmente intercaladas)
            if (clouds.isNotEmpty()) {
                drawMinimalSkyClouds(
                    clouds = clouds,
                    layerFilter = 0,
                    timeSec = timeSec,
                    litBrush = cloudLitUnitBrush,
                    shadeBrush = cloudShadeUnitBrush,
                )
            }

            // 2c. Sol real (dia/nascer/pôr do sol) ou Lua real (noite)
            if (sunPos.isVisible && sunPos.alpha > 0.01f) {
                drawMinimalSun(
                    xNorm = sunPos.xNorm,
                    yNorm = sunPos.yNorm,
                    sunAlpha = sunPos.alpha,
                    period = effectivePeriod,
                    showRays = !ultraLight && effectiveCondition != DomainWeatherCondition.CLOUDY,
                )
            } else if (moonPos.isVisible && moonPos.alpha > 0.01f) {
                drawMinimalMoon(
                    xNorm = moonPos.xNorm,
                    yNorm = moonPos.yNorm,
                    alpha = moonPos.alpha,
                    phaseIndex = moonPos.phaseIndex,
                    illumination = moonPos.illuminationFraction,
                    pathCache = moonPathCache,
                )
            }

            // 2d. Camada de nuvens intermédias / frontais (deslize suave sobre o céu)
            if (clouds.isNotEmpty()) {
                drawMinimalSkyClouds(
                    clouds = clouds,
                    layerFilter = 1,
                    timeSec = timeSec,
                    litBrush = cloudLitUnitBrush,
                    shadeBrush = cloudShadeUnitBrush,
                )
            }

            // 2e. Precipitação e fenómenos atmosféricos
            if (hasFog) {
                drawMinimalFogVeils(
                    timeSec = timeSec,
                    isNight = isNight,
                    period = effectivePeriod,
                    ultraLight = ultraLight,
                )
            }

            if (rainStreaks.isNotEmpty()) {
                drawMinimalRainStreaks(
                    streaks = rainStreaks,
                    timeSec = timeSec,
                    isNight = isNight,
                )
            }

            if (snowFlakes.isNotEmpty()) {
                drawMinimalSnowFlakes(
                    flakes = snowFlakes,
                    timeSec = timeSec,
                    isNight = isNight,
                )
            }

            val flash = stormFlashAlpha.value
            if (flash > 0.005f) {
                drawMinimalStormTopFlash(
                    flashAlpha = flash,
                    horizontalFraction = stormFlashX,
                )
            }
        }

        // 3. Scrims discretos de legibilidade atrás do relógio (topo) e da fila de apps (base)
        if (showReadabilityScrim) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val isBrightDay = effectivePeriod == DayPeriod.DAY &&
                            effectiveCondition != DomainWeatherCondition.STORM_DRY &&
                            effectiveCondition != DomainWeatherCondition.STORM_WET
                        val topAlpha = when {
                            isNight -> 0.12f
                            isBrightDay || hasFog -> 0.24f
                            else -> 0.18f
                        }
                        val bottomAlpha = when {
                            isNight -> 0.20f
                            isBrightDay || hasFog -> 0.34f
                            else -> 0.28f
                        }
                        val topBrush = Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = topAlpha),
                            0.55f to Color.Black.copy(alpha = topAlpha * 0.36f),
                            1.00f to Color.Transparent,
                            startY = 0f,
                            endY = size.height * 0.28f,
                        )
                        val bottomBrush = Brush.verticalGradient(
                            0.00f to Color.Transparent,
                            0.52f to Color.Black.copy(alpha = bottomAlpha * 0.42f),
                            1.00f to Color.Black.copy(alpha = bottomAlpha),
                            startY = size.height * 0.64f,
                            endY = size.height,
                        )
                        onDrawBehind {
                            drawRect(brush = topBrush)
                            drawRect(brush = bottomBrush)
                        }
                    },
            )
        }

        // 4. Scrim progressivo de navegação (Início / Continuar a Ver) desenhado na fase Draw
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

private data class MinimalSunVisual(
    val xNorm: Float,
    val yNorm: Float,
    val alpha: Float,
    val isVisible: Boolean,
)

private data class MinimalMoonVisual(
    val xNorm: Float,
    val yNorm: Float,
    val alpha: Float,
    val phaseIndex: Int,
    val illuminationFraction: Float,
    val isVisible: Boolean,
)

private fun resolveMinimalSunVisual(
    sun: io.pureg.launcher.feature.wallpaper.domain.SunPosition,
    period: DayPeriod,
    condition: DomainWeatherCondition,
): MinimalSunVisual {
    if (period == DayPeriod.NIGHT || condition.occludesCelestials) {
        return MinimalSunVisual(xNorm = 0.5f, yNorm = 0.42f, alpha = 0f, isVisible = false)
    }

    val progress = when {
        sun.isVisible -> sun.progress.coerceIn(0.02f, 0.98f)
        period == DayPeriod.SUNRISE -> 0.08f
        period == DayPeriod.SUNSET -> 0.92f
        else -> stageFallbackProgress(sun.stage)
    }

    // Arco celeste amplo e natural em céu aberto (sempre abaixo da barra superior e acima das apps)
    val xNorm = 0.16f + progress * 0.68f
    val arcElevation = sin(progress * PI).toFloat().coerceIn(0f, 1f)
    val yNorm = (0.44f - arcElevation * 0.23f).coerceIn(0.20f, 0.45f)

    val rawAlpha = if (sun.isVisible) {
        sun.alpha
    } else {
        when (condition) {
            DomainWeatherCondition.CLEAR -> 0.95f
            DomainWeatherCondition.PARTLY_CLOUDY -> 0.72f
            DomainWeatherCondition.CLOUDY -> 0.24f
            else -> 0f
        }
    }
    val effectiveAlpha = when (condition) {
        DomainWeatherCondition.CLOUDY -> (rawAlpha * 0.58f).coerceAtMost(0.24f)
        else -> rawAlpha.coerceIn(0f, 1f)
    }

    return MinimalSunVisual(
        xNorm = xNorm,
        yNorm = yNorm,
        alpha = effectiveAlpha,
        isVisible = effectiveAlpha > 0.01f,
    )
}

private fun resolveMinimalMoonVisual(
    moon: io.pureg.launcher.feature.wallpaper.domain.MoonPosition,
    period: DayPeriod,
    condition: DomainWeatherCondition,
): MinimalMoonVisual {
    if (period != DayPeriod.NIGHT ||
        condition.occludesCelestials ||
        condition == DomainWeatherCondition.CLOUDY ||
        moon.phaseIndex <= 0
    ) {
        return MinimalMoonVisual(
            xNorm = 0.5f,
            yNorm = 0.30f,
            alpha = 0f,
            phaseIndex = moon.phaseIndex,
            illuminationFraction = moon.illuminationFraction,
            isVisible = false,
        )
    }

    val progress = if (moon.progress in 0.01f..0.99f) {
        moon.progress
    } else {
        stageFallbackProgress(moon.stage)
    }
    val xNorm = 0.20f + progress * 0.60f
    val arcElevation = sin(progress * PI).toFloat().coerceIn(0f, 1f)
    val yNorm = (0.37f - arcElevation * 0.17f).coerceIn(0.19f, 0.38f)

    val baseAlpha = if (moon.isVisible && moon.alpha > 0.01f) {
        moon.alpha
    } else {
        when (condition) {
            DomainWeatherCondition.CLEAR -> 0.96f
            DomainWeatherCondition.PARTLY_CLOUDY -> 0.70f
            else -> 0f
        }
    }

    return MinimalMoonVisual(
        xNorm = xNorm,
        yNorm = yNorm,
        alpha = baseAlpha.coerceIn(0f, 1f),
        phaseIndex = moon.phaseIndex.coerceIn(0, 7),
        illuminationFraction = moon.illuminationFraction.coerceIn(0f, 1f),
        isVisible = baseAlpha > 0.01f,
    )
}

private fun stageFallbackProgress(stage: CelestialStage): Float = when (stage) {
    CelestialStage.RISE -> 0.10f
    CelestialStage.EARLY -> 0.30f
    CelestialStage.ZENITH -> 0.50f
    CelestialStage.LATE -> 0.72f
    CelestialStage.SET -> 0.90f
}

private fun buildFallbackCelestialState(
    period: DayPeriod,
    condition: DomainWeatherCondition,
    cloudCoverPercent: Int,
): CelestialState {
    val now = ZonedDateTime.now()
    val nowMinutes = when (period) {
        DayPeriod.SUNRISE -> WallpaperStateResolver.DEFAULT_SUNRISE_MINUTES + 15.0
        DayPeriod.DAY -> (now.hour * 60.0 + now.minute).coerceIn(
            WallpaperStateResolver.DEFAULT_SUNRISE_MINUTES + 60.0,
            WallpaperStateResolver.DEFAULT_SUNSET_MINUTES - 60.0,
        )
        DayPeriod.SUNSET -> WallpaperStateResolver.DEFAULT_SUNSET_MINUTES - 15.0
        DayPeriod.NIGHT -> {
            val m = now.hour * 60.0 + now.minute
            if (m in WallpaperStateResolver.DEFAULT_SUNRISE_MINUTES..WallpaperStateResolver.DEFAULT_SUNSET_MINUTES) {
                22.0 * 60.0
            } else {
                m
            }
        }
    }
    return CelestialPositionCalculator.calculate(
        nowMinutesOfDay = nowMinutes,
        sunriseMinutesOfDay = WallpaperStateResolver.DEFAULT_SUNRISE_MINUTES,
        sunsetMinutesOfDay = WallpaperStateResolver.DEFAULT_SUNSET_MINUTES,
        latitude = WallpaperStateResolver.DEFAULT_LATITUDE,
        moonPhase = MoonPhaseCalculator.calculate(Instant.now()),
        condition = condition,
        cloudCoverPercent = cloudCoverPercent,
        useFixedNightArcForMoon = true,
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
    val clearBase = when (period) {
        DayPeriod.SUNRISE -> SkyPalette(
            stop0 = Color(0xFF1A315E),
            stop1 = Color(0xFF395C94),
            stop2 = Color(0xFF7E7CA5),
            stop3 = Color(0xFFD69A82),
            stop4 = Color(0xFFF3C696),
            horizonGlow = Color(0xFFFFD8A6),
            horizonGlowAlpha = 0.34f,
            cloudLitColor = Color(0xFFFFE5CA),
            cloudShadeColor = Color(0xFFA28DA8),
        )
        DayPeriod.DAY -> SkyPalette(
            stop0 = Color(0xFF1755A1),
            stop1 = Color(0xFF2D78C4),
            stop2 = Color(0xFF539DDD),
            stop3 = Color(0xFF87C0EA),
            stop4 = Color(0xFFBADCF3),
            horizonGlow = Color(0xFFEAF6FF),
            horizonGlowAlpha = 0.26f,
            cloudLitColor = Color(0xFFFFFFFF),
            cloudShadeColor = Color(0xFFB8CFE5),
        )
        DayPeriod.SUNSET -> SkyPalette(
            stop0 = Color(0xFF142246),
            stop1 = Color(0xFF373B6D),
            stop2 = Color(0xFF855A79),
            stop3 = Color(0xFFD27D62),
            stop4 = Color(0xFFF0B078),
            horizonGlow = Color(0xFFFFC186),
            horizonGlowAlpha = 0.36f,
            cloudLitColor = Color(0xFFFFD3AE),
            cloudShadeColor = Color(0xFF7B5C7B),
        )
        DayPeriod.NIGHT -> SkyPalette(
            stop0 = Color(0xFF040812),
            stop1 = Color(0xFF081124),
            stop2 = Color(0xFF0D1B36),
            stop3 = Color(0xFF142747),
            stop4 = Color(0xFF1C355A),
            horizonGlow = Color(0xFF6B93C6),
            horizonGlowAlpha = 0.14f,
            cloudLitColor = Color(0xFF5B7394),
            cloudShadeColor = Color(0xFF1D2C45),
        )
    }

    val overcastTarget = when (period) {
        DayPeriod.SUNRISE, DayPeriod.SUNSET -> SkyPalette(
            stop0 = Color(0xFF2B3446),
            stop1 = Color(0xFF424B5E),
            stop2 = Color(0xFF636878),
            stop3 = Color(0xFF867E86),
            stop4 = Color(0xFFA69896),
            horizonGlow = Color(0xFFD9C0B4),
            horizonGlowAlpha = 0.14f,
            cloudLitColor = Color(0xFFBEB7BE),
            cloudShadeColor = Color(0xFF5B6170),
        )
        DayPeriod.DAY -> SkyPalette(
            stop0 = Color(0xFF485A6E),
            stop1 = Color(0xFF5E7185),
            stop2 = Color(0xFF778A9D),
            stop3 = Color(0xFF93A5B6),
            stop4 = Color(0xFFB0C0CE),
            horizonGlow = Color(0xFFDCE6F0),
            horizonGlowAlpha = 0.14f,
            cloudLitColor = Color(0xFFD9E2EC),
            cloudShadeColor = Color(0xFF7B8D9F),
        )
        DayPeriod.NIGHT -> SkyPalette(
            stop0 = Color(0xFF0A101B),
            stop1 = Color(0xFF111A29),
            stop2 = Color(0xFF192537),
            stop3 = Color(0xFF213044),
            stop4 = Color(0xFF2A3B52),
            horizonGlow = Color(0xFF586E8C),
            horizonGlowAlpha = 0.08f,
            cloudLitColor = Color(0xFF475870),
            cloudShadeColor = Color(0xFF1A2535),
        )
    }

    val rainTarget = when (period) {
        DayPeriod.NIGHT -> SkyPalette(
            stop0 = Color(0xFF060B14),
            stop1 = Color(0xFF0D1624),
            stop2 = Color(0xFF142134),
            stop3 = Color(0xFF1C2C42),
            stop4 = Color(0xFF243750),
            horizonGlow = Color(0xFF4C678A),
            horizonGlowAlpha = 0.07f,
            cloudLitColor = Color(0xFF3E4F66),
            cloudShadeColor = Color(0xFF162030),
        )
        else -> SkyPalette(
            stop0 = Color(0xFF2F3F52),
            stop1 = Color(0xFF405368),
            stop2 = Color(0xFF53687E),
            stop3 = Color(0xFF697F94),
            stop4 = Color(0xFF8095A8),
            horizonGlow = Color(0xFFB4C5D6),
            horizonGlowAlpha = 0.10f,
            cloudLitColor = Color(0xFFA7B7C7),
            cloudShadeColor = Color(0xFF4A5D70),
        )
    }

    val stormTarget = when (period) {
        DayPeriod.NIGHT -> SkyPalette(
            stop0 = Color(0xFF04070E),
            stop1 = Color(0xFF080E1A),
            stop2 = Color(0xFF0F1828),
            stop3 = Color(0xFF162236),
            stop4 = Color(0xFF1D2C43),
            horizonGlow = Color(0xFF465E80),
            horizonGlowAlpha = 0.06f,
            cloudLitColor = Color(0xFF364559),
            cloudShadeColor = Color(0xFF111926),
        )
        else -> SkyPalette(
            stop0 = Color(0xFF1C2634),
            stop1 = Color(0xFF283546),
            stop2 = Color(0xFF364558),
            stop3 = Color(0xFF47576B),
            stop4 = Color(0xFF5A6B7E),
            horizonGlow = Color(0xFF8EA1B5),
            horizonGlowAlpha = 0.08f,
            cloudLitColor = Color(0xFF7B8C9E),
            cloudShadeColor = Color(0xFF2F3C4C),
        )
    }

    val snowTarget = when (period) {
        DayPeriod.NIGHT -> SkyPalette(
            stop0 = Color(0xFF0C1524),
            stop1 = Color(0xFF142136),
            stop2 = Color(0xFF1D2E47),
            stop3 = Color(0xFF273B57),
            stop4 = Color(0xFF334966),
            horizonGlow = Color(0xFF7A94B5),
            horizonGlowAlpha = 0.12f,
            cloudLitColor = Color(0xFF6B809B),
            cloudShadeColor = Color(0xFF26364D),
        )
        else -> SkyPalette(
            stop0 = Color(0xFF63788E),
            stop1 = Color(0xFF7B90A6),
            stop2 = Color(0xFF95A8BC),
            stop3 = Color(0xFFB0C1D2),
            stop4 = Color(0xFFCBD8E5),
            horizonGlow = Color(0xFFEAF2FA),
            horizonGlowAlpha = 0.16f,
            cloudLitColor = Color(0xFFE6EEF6),
            cloudShadeColor = Color(0xFF9AAEC2),
        )
    }

    val fogTarget = when (period) {
        DayPeriod.NIGHT -> SkyPalette(
            stop0 = Color(0xFF111A26),
            stop1 = Color(0xFF192433),
            stop2 = Color(0xFF223041),
            stop3 = Color(0xFF2C3B4E),
            stop4 = Color(0xFF36475C),
            horizonGlow = Color(0xFF6E839E),
            horizonGlowAlpha = 0.14f,
            cloudLitColor = Color(0xFF5D7087),
            cloudShadeColor = Color(0xFF293647),
        )
        DayPeriod.SUNRISE, DayPeriod.SUNSET -> SkyPalette(
            stop0 = Color(0xFF5B6170),
            stop1 = Color(0xFF747885),
            stop2 = Color(0xFF91929D),
            stop3 = Color(0xFFAEAAB0),
            stop4 = Color(0xFFC8C2C2),
            horizonGlow = Color(0xFFEAE2DC),
            horizonGlowAlpha = 0.22f,
            cloudLitColor = Color(0xFFDBD5D5),
            cloudShadeColor = Color(0xFF8C8C96),
        )
        DayPeriod.DAY -> SkyPalette(
            stop0 = Color(0xFF7F90A0),
            stop1 = Color(0xFF93A3B2),
            stop2 = Color(0xFFA8B6C3),
            stop3 = Color(0xFFBCC8D3),
            stop4 = Color(0xFFD1DBE3),
            horizonGlow = Color(0xFFF0F5F9),
            horizonGlowAlpha = 0.22f,
            cloudLitColor = Color(0xFFE7EEF4),
            cloudShadeColor = Color(0xFFA8B6C4),
        )
    }

    return when (condition) {
        DomainWeatherCondition.CLEAR -> {
            val subtleHaze = (cloudCoverPercent / 100f * 0.16f).coerceIn(0f, 0.10f)
            lerpPalette(clearBase, overcastTarget, subtleHaze)
        }
        DomainWeatherCondition.PARTLY_CLOUDY -> {
            val mix = (0.16f + (cloudCoverPercent / 100f) * 0.22f).coerceIn(0.18f, 0.36f)
            lerpPalette(clearBase, overcastTarget, mix)
        }
        DomainWeatherCondition.CLOUDY -> {
            val mix = (0.58f + (cloudCoverPercent / 100f) * 0.28f).coerceIn(0.62f, 0.86f)
            lerpPalette(clearBase, overcastTarget, mix)
        }
        DomainWeatherCondition.RAIN -> lerpPalette(overcastTarget, rainTarget, 0.85f)
        DomainWeatherCondition.STORM_DRY,
        DomainWeatherCondition.STORM_WET,
        -> stormTarget
        DomainWeatherCondition.SNOW -> lerpPalette(overcastTarget, snowTarget, 0.82f)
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
        horizonGlowAlpha = a.horizonGlowAlpha + (b.horizonGlowAlpha - a.horizonGlowAlpha) * f,
        cloudLitColor = lerp(a.cloudLitColor, b.cloudLitColor, f),
        cloudShadeColor = lerp(a.cloudShadeColor, b.cloudShadeColor, f),
    )
}

private fun DrawScope.drawMinimalSun(
    xNorm: Float,
    yNorm: Float,
    sunAlpha: Float,
    period: DayPeriod,
    showRays: Boolean,
) {
    val center = Offset(xNorm * size.width, yNorm * size.height)
    val minDim = size.minDimension
    val clampedAlpha = sunAlpha.coerceIn(0f, 1f)
    val isGoldenHour = period == DayPeriod.SUNRISE || period == DayPeriod.SUNSET

    // Dia: núcleo branco limpo (#FFFFFF) e halo suave em Screen (sem "gema de ovo").
    // Nascer/Pôr do sol: tons dourados/quentes suaves.
    val coreColor = if (isGoldenHour) Color(0xFFFFFDF8) else Color(0xFFFFFFFF)
    val coreMidColor = if (isGoldenHour) Color(0xFFFFF5DF) else Color(0xFFFFFFFF)
    val innerCorona = if (isGoldenHour) Color(0xFFFFEBC0) else Color(0xFFFFFDF7)
    val outerHalo = if (isGoldenHour) Color(0xFFFFB463) else Color(0xFFFFF8E6)

    // 1. Halo atmosférico largo com queda exponencial suave
    val outerRadius = minDim * 0.28f
    val outerPeak = (if (isGoldenHour) 0.34f else 0.27f) * clampedAlpha
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to outerHalo.copy(alpha = outerPeak),
            0.22f to outerHalo.copy(alpha = outerPeak * 0.56f),
            0.46f to outerHalo.copy(alpha = outerPeak * 0.24f),
            0.74f to outerHalo.copy(alpha = outerPeak * 0.06f),
            1.00f to Color.Transparent,
            center = center,
            radius = outerRadius,
        ),
        radius = outerRadius,
        center = center,
        blendMode = BlendMode.Screen,
    )

    // 2. Raios de difração muito finos e subtis (naturalidade fotográfica)
    if (showRays) {
        val rayLen = minDim * 0.095f
        val rayAlpha = (if (isGoldenHour) 0.14f else 0.10f) * clampedAlpha
        val strokeW = (minDim * 0.0022f).coerceAtLeast(1.2f)
        for (k in 0 until 3) {
            val angleRad = Math.toRadians(15.0 + k * 60.0)
            val dx = (cos(angleRad) * rayLen).toFloat()
            val dy = (sin(angleRad) * rayLen).toFloat()
            val p1 = Offset(center.x - dx, center.y - dy)
            val p2 = Offset(center.x + dx, center.y + dy)
            drawLine(
                brush = Brush.linearGradient(
                    0.00f to Color.Transparent,
                    0.36f to outerHalo.copy(alpha = rayAlpha * 0.28f),
                    0.50f to coreColor.copy(alpha = rayAlpha),
                    0.64f to outerHalo.copy(alpha = rayAlpha * 0.28f),
                    1.00f to Color.Transparent,
                    start = p1,
                    end = p2,
                ),
                start = p1,
                end = p2,
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
                blendMode = BlendMode.Screen,
            )
        }
    }

    // 3. Coroa interna luminosa
    val midRadius = minDim * 0.095f
    val midPeak = (if (isGoldenHour) 0.76f else 0.80f) * clampedAlpha
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to innerCorona.copy(alpha = midPeak),
            0.22f to innerCorona.copy(alpha = midPeak * 0.62f),
            0.46f to outerHalo.copy(alpha = midPeak * 0.25f),
            0.74f to outerHalo.copy(alpha = midPeak * 0.06f),
            1.00f to Color.Transparent,
            center = center,
            radius = midRadius,
        ),
        radius = midRadius,
        center = center,
        blendMode = BlendMode.Screen,
    )

    // 4. Núcleo solar limpo e incandescente
    val diskRadius = minDim * 0.028f
    val diskPeak = ((if (isGoldenHour) 0.96f else 0.98f) * clampedAlpha).coerceIn(0f, 0.98f)
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to coreColor.copy(alpha = diskPeak),
            0.50f to coreMidColor.copy(alpha = diskPeak * 0.95f),
            0.76f to innerCorona.copy(alpha = diskPeak * 0.60f),
            0.91f to outerHalo.copy(alpha = diskPeak * 0.20f),
            1.00f to Color.Transparent,
            center = center,
            radius = diskRadius,
        ),
        radius = diskRadius,
        center = center,
        blendMode = BlendMode.Screen,
    )
}

private fun DrawScope.drawMinimalMoon(
    xNorm: Float,
    yNorm: Float,
    alpha: Float,
    phaseIndex: Int,
    illumination: Float,
    pathCache: MinimalMoonPathCache,
) {
    val clampedPhase = phaseIndex.coerceIn(0, 7)
    if (clampedPhase == 0 || alpha <= 0.005f) return

    val clampedIllum = illumination.coerceIn(0f, 1f)
    val center = Offset(xNorm * size.width, yNorm * size.height)
    val radius = (size.minDimension * 0.036f).coerceIn(20f, 54f)

    // 1. Luar atmosférico subtil em BlendMode.Screen
    val outerMoonGlowRadius = radius * 4.2f
    val outerMoonGlowPeak = (0.12f * alpha * (0.25f + 0.75f * clampedIllum)).coerceIn(0f, 0.14f)
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color(0xFFBBD3F0).copy(alpha = outerMoonGlowPeak),
            0.35f to Color(0xFFA2C0E6).copy(alpha = outerMoonGlowPeak * 0.42f),
            0.72f to Color(0xFF7FA4D4).copy(alpha = outerMoonGlowPeak * 0.10f),
            1.00f to Color.Transparent,
            center = center,
            radius = outerMoonGlowRadius,
        ),
        radius = outerMoonGlowRadius,
        center = center,
        blendMode = BlendMode.Screen,
    )

    // 2. Halo interior prateado curto junto ao disco
    val innerGlowRadius = radius * 1.90f
    val innerGlowPeak = (0.16f * alpha * (0.30f + 0.70f * clampedIllum)).coerceIn(0f, 0.18f)
    drawCircle(
        brush = Brush.radialGradient(
            0.00f to Color(0xFFD6E6FA).copy(alpha = innerGlowPeak),
            0.52f to Color(0xFFC4DAF4).copy(alpha = innerGlowPeak * 0.58f),
            0.76f to Color(0xFFA8C6E8).copy(alpha = innerGlowPeak * 0.12f),
            1.00f to Color.Transparent,
            center = center,
            radius = innerGlowRadius,
        ),
        radius = innerGlowRadius,
        center = center,
        blendMode = BlendMode.Screen,
    )

    // 3. Disco lunar prateado respeitando a fase lunar real
    val phaseAngle = (clampedPhase / 8.0) * 2.0 * PI
    val litPath = buildMinimalMoonLitPath(
        cx = center.x,
        cy = center.y,
        r = radius,
        phaseAngleRad = phaseAngle,
        cache = pathCache,
    )

    val coreColor = lerp(Color(0xFFF0F4FA), Color(0xFFE0E7F1), clampedIllum)
    val midColor = lerp(Color(0xFFD5DFEC), Color(0xFFC5D0DD), clampedIllum)
    val edgeColor = lerp(Color(0xFFB4C2D6), Color(0xFFA3B2C6), clampedIllum)

    clipPath(litPath) {
        drawCircle(
            brush = Brush.radialGradient(
                0.00f to coreColor.copy(alpha = alpha),
                0.60f to midColor.copy(alpha = alpha),
                1.00f to edgeColor.copy(alpha = alpha * 0.94f),
                center = Offset(center.x - radius * 0.18f, center.y - radius * 0.22f),
                radius = radius * 1.25f,
            ),
            radius = radius,
            center = center,
        )
        // Mares lunares muito subtis para naturalidade em ecrãs 4K
        drawCircle(
            color = Color(0xFF738499).copy(alpha = 0.24f * alpha),
            radius = radius * 0.34f,
            center = Offset(center.x + radius * 0.20f, center.y - radius * 0.18f),
        )
        drawCircle(
            color = Color(0xFF738499).copy(alpha = 0.19f * alpha),
            radius = radius * 0.26f,
            center = Offset(center.x - radius * 0.22f, center.y + radius * 0.20f),
        )
        drawCircle(
            color = Color(0xFF6D7E93).copy(alpha = 0.13f * alpha),
            radius = radius * 0.19f,
            center = Offset(center.x + radius * 0.06f, center.y + radius * 0.26f),
        )
    }
}

private fun buildMinimalMoonLitPath(
    cx: Float,
    cy: Float,
    r: Float,
    phaseAngleRad: Double,
    cache: MinimalMoonPathCache,
): Path {
    if (cache.cx == cx && cache.cy == cy && cache.r == r && cache.phaseAngleRad == phaseAngleRad) {
        return cache.path
    }
    val path = cache.path
    path.reset()
    val steps = 32
    val cosTheta = cos(phaseAngleRad)
    val sinTheta = sin(phaseAngleRad)
    val limbSign = if (sinTheta >= 0.0) 1.0 else -1.0
    val rxTerminator = abs(cosTheta) * r
    val terminatorSign = if (cosTheta >= 0.0) limbSign else -limbSign

    for (i in 0..steps) {
        val phi = -PI / 2.0 + (PI * i / steps)
        val x = cx + (limbSign * r * cos(phi)).toFloat()
        val y = cy + (r * sin(phi)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    for (i in steps downTo 0) {
        val phi = -PI / 2.0 + (PI * i / steps)
        val x = cx + (terminatorSign * rxTerminator * cos(phi)).toFloat()
        val y = cy + (r * sin(phi)).toFloat()
        path.lineTo(x, y)
    }
    path.close()
    cache.cx = cx
    cache.cy = cy
    cache.r = r
    cache.phaseAngleRad = phaseAngleRad
    return path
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
        // Extinção atmosférica natural junto ao horizonte inferior
        val horizonFade = (1f - ((star.yFraction - 0.45f) / 0.36f).coerceIn(0f, 1f))
        if (horizonFade <= 0.02f) continue
        val twinkle = if (twinkleEnabled) {
            0.72f + 0.28f * sin(timeSec * star.twinkleSpeed + star.twinklePhase)
        } else {
            0.90f
        }
        val alpha = (star.baseAlpha * visibility * horizonFade * twinkle).coerceIn(0f, 0.92f)
        if (alpha <= 0.02f) continue

        val center = Offset(star.xFraction * w, star.yFraction * h)
        val radiusPx = star.radiusDp.dp.toPx()
        if (star.hasSoftHalo && twinkleEnabled) {
            drawCircle(
                color = star.color.copy(alpha = alpha * 0.22f),
                radius = radiusPx * 2.5f,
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

private fun DrawScope.drawMinimalSkyClouds(
    clouds: List<SkyCloudSpec>,
    layerFilter: Int,
    timeSec: Float,
    litBrush: Brush,
    shadeBrush: Brush,
) {
    val w = size.width
    val h = size.height
    val wrapSpan = 1.56f // margem extra dos dois lados para entrada/saída perfeitamente contínua

    for (i in clouds.indices) {
        val cloud = clouds[i]
        if (cloud.layerIndex != layerFilter) continue

        val normX = ((cloud.startXFraction + timeSec * cloud.speedPerSec) % wrapSpan) - 0.28f
        val baseX = normX * w
        val baseY = cloud.yFraction * h

        val puffs = cloud.puffs
        for (p in puffs.indices) {
            val puff = puffs[p]
            val cx = baseX + puff.offsetXFraction * w
            val cy = baseY + puff.offsetYFraction * h
            val rx = (puff.radiusXFraction * w).coerceAtLeast(16f)
            val ry = (puff.radiusYFraction * h).coerceAtLeast(12f)
            val puffAlpha = (cloud.baseAlpha * puff.alphaScale).coerceIn(0f, 0.85f)
            if (puffAlpha <= 0.008f) continue

            val brush = if (puff.useShadeTone) shadeBrush else litBrush
            withTransform({
                translate(left = cx, top = cy)
                scale(
                    scaleX = rx / UNIT_CLOUD_BRUSH_RADIUS,
                    scaleY = ry / UNIT_CLOUD_BRUSH_RADIUS,
                    pivot = Offset.Zero,
                )
            }) {
                drawCircle(
                    brush = brush,
                    radius = UNIT_CLOUD_BRUSH_RADIUS,
                    center = Offset.Zero,
                    alpha = puffAlpha,
                )
            }
        }
    }
}

private fun DrawScope.drawMinimalFogVeils(
    timeSec: Float,
    isNight: Boolean,
    period: DayPeriod,
    ultraLight: Boolean,
) {
    val mistColor = when {
        isNight -> Color(0xFF8AA2BF)
        period == DayPeriod.SUNRISE || period == DayPeriod.SUNSET -> Color(0xFFE0D7D5)
        else -> Color(0xFFE4ECF3)
    }
    val baseAlpha = if (isNight) 0.14f else 0.22f
    val drift1 = sin(timeSec * 0.09f) * size.width * 0.06f
    val drift2 = sin(timeSec * 0.06f + 1.9f) * size.width * 0.05f

    // Véu inferior amplo de nevoeiro
    drawRect(
        brush = Brush.verticalGradient(
            0.00f to Color.Transparent,
            0.48f to mistColor.copy(alpha = baseAlpha * 0.52f),
            1.00f to mistColor.copy(alpha = baseAlpha),
            startY = size.height * 0.44f,
            endY = size.height,
        ),
    )

    // Bancos laterais lentos
    drawRect(
        brush = Brush.radialGradient(
            0.00f to mistColor.copy(alpha = baseAlpha * 0.90f),
            0.55f to mistColor.copy(alpha = baseAlpha * 0.36f),
            1.00f to Color.Transparent,
            center = Offset(size.width * 0.24f + drift1, size.height * 0.72f),
            radius = size.width * 0.54f,
        ),
    )

    if (!ultraLight) {
        drawRect(
            brush = Brush.radialGradient(
                0.00f to mistColor.copy(alpha = baseAlpha * 0.82f),
                0.55f to mistColor.copy(alpha = baseAlpha * 0.30f),
                1.00f to Color.Transparent,
                center = Offset(size.width * 0.78f - drift2, size.height * 0.66f),
                radius = size.width * 0.50f,
            ),
        )
    }
}

private fun DrawScope.drawMinimalRainStreaks(
    streaks: List<SkyRainStreak>,
    timeSec: Float,
    isNight: Boolean,
) {
    val w = size.width
    val h = size.height
    val strokeColor = if (isNight) Color(0xFFBBD4F2) else Color(0xFFE2F0FF)

    for (i in streaks.indices) {
        val s = streaks[i]
        val cycle = (s.yOffset + timeSec * s.speedPerSec) % 1.24f
        val startY = (cycle - 0.12f) * h
        val dy = s.lengthFraction * h
        val dx = -dy * s.slantRatio
        val startX = s.xFraction * w + (cycle - 0.5f) * (-0.08f * w)

        drawLine(
            color = strokeColor.copy(alpha = s.alpha),
            start = Offset(startX, startY),
            end = Offset(startX + dx, startY + dy),
            strokeWidth = s.strokeDp.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawMinimalSnowFlakes(
    flakes: List<SkySnowFlake>,
    timeSec: Float,
    isNight: Boolean,
) {
    val w = size.width
    val h = size.height
    val flakeColor = if (isNight) Color(0xFFDCE8F8) else Color(0xFFF6FAFF)

    for (i in flakes.indices) {
        val f = flakes[i]
        val yCycle = (f.yOffset + timeSec * f.speedPerSec) % 1.12f
        val cy = (yCycle - 0.06f) * h
        val driftX = sin(timeSec * f.driftFreqRad + f.phaseRad) * f.driftAmplitudeFraction * w
        val cx = ((f.xFraction * w + driftX) % w + w) % w
        val radiusPx = f.radiusDp.dp.toPx()

        drawCircle(
            color = flakeColor.copy(alpha = f.alpha * 0.28f),
            radius = radiusPx * 1.85f,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = flakeColor.copy(alpha = f.alpha),
            radius = radiusPx,
            center = Offset(cx, cy),
        )
    }
}

private fun DrawScope.drawMinimalStormTopFlash(
    flashAlpha: Float,
    horizontalFraction: Float,
) {
    val center = Offset(x = size.width * horizontalFraction, y = -size.height * 0.04f)
    val radius = size.width * 0.60f
    drawRect(
        brush = Brush.radialGradient(
            0.00f to Color(0xFFEAF4FF).copy(alpha = flashAlpha),
            0.38f to Color(0xFFC4DCFF).copy(alpha = flashAlpha * 0.48f),
            0.76f to Color(0xFF98BFF5).copy(alpha = flashAlpha * 0.10f),
            1.00f to Color.Transparent,
            center = center,
            radius = radius,
        ),
        size = Size(size.width, size.height * 0.52f),
        blendMode = BlendMode.Screen,
    )
}

internal fun buildSkyStars(ultraLight: Boolean): List<SkyStar> {
    val count = if (ultraLight) 36 else 92
    val rng = Random(7331)
    val palette = arrayOf(
        Color(0xFFFFFFFF),
        Color(0xFFE3EEFF),
        Color(0xFFFFF4E3),
        Color(0xFFD4E6FF),
    )
    return List(count) { idx ->
        val isBright = idx % 8 == 0
        SkyStar(
            xFraction = rng.nextFloat(),
            yFraction = 0.03f + rng.nextFloat() * 0.74f,
            radiusDp = if (isBright) 1.35f + rng.nextFloat() * 0.65f else 0.70f + rng.nextFloat() * 0.75f,
            baseAlpha = if (isBright) 0.56f + rng.nextFloat() * 0.28f else 0.22f + rng.nextFloat() * 0.42f,
            twinkleSpeed = 0.55f + rng.nextFloat() * 1.15f,
            twinklePhase = rng.nextFloat() * (2f * PI.toFloat()),
            color = palette[rng.nextInt(palette.size)],
            hasSoftHalo = isBright,
        )
    }
}

internal fun buildSkyClouds(
    condition: DomainWeatherCondition,
    cloudCoverPercent: Int,
    ultraLight: Boolean,
): List<SkyCloudSpec> {
    val rng = Random(8423 + condition.ordinal * 31)
    val (farCount, nearCount, alphaMin, alphaMax) = when (condition) {
        DomainWeatherCondition.CLEAR -> {
            if (cloudCoverPercent < 15) {
                return emptyList()
            }
            Quad(if (ultraLight) 1 else 2, 0, 0.08f, 0.14f)
        }
        DomainWeatherCondition.PARTLY_CLOUDY -> {
            val scale = (cloudCoverPercent / 65f).coerceIn(0.6f, 1.15f)
            Quad(
                if (ultraLight) 2 else 3,
                if (ultraLight) 0 else 2,
                0.16f * scale,
                0.28f * scale,
            )
        }
        DomainWeatherCondition.CLOUDY -> Quad(
            if (ultraLight) 3 else 5,
            if (ultraLight) 1 else 4,
            0.24f,
            0.40f,
        )
        DomainWeatherCondition.RAIN -> Quad(
            if (ultraLight) 3 else 5,
            if (ultraLight) 1 else 4,
            0.30f,
            0.48f,
        )
        DomainWeatherCondition.STORM_DRY,
        DomainWeatherCondition.STORM_WET,
        -> Quad(
            if (ultraLight) 3 else 5,
            if (ultraLight) 1 else 5,
            0.34f,
            0.54f,
        )
        DomainWeatherCondition.SNOW -> Quad(
            if (ultraLight) 2 else 4,
            if (ultraLight) 1 else 3,
            0.22f,
            0.36f,
        )
        DomainWeatherCondition.FOG -> Quad(
            if (ultraLight) 2 else 3,
            if (ultraLight) 1 else 2,
            0.16f,
            0.28f,
        )
    }

    val result = ArrayList<SkyCloudSpec>(farCount + nearCount)

    fun makeCloud(layerIndex: Int, slotIndex: Int, totalInLayer: Int): SkyCloudSpec {
        val isNear = layerIndex == 1
        val isHeavy = condition == DomainWeatherCondition.CLOUDY ||
            condition == DomainWeatherCondition.RAIN ||
            condition.isStorm
        val spacing = 1.56f / totalInLayer.coerceAtLeast(1)
        val startX = (slotIndex * spacing + rng.nextFloat() * spacing * 0.45f) % 1.56f
        val yRangeTop = if (condition == DomainWeatherCondition.FOG) 0.42f else if (isNear) 0.16f else 0.10f
        val yRangeSpan = if (condition == DomainWeatherCondition.FOG) 0.44f else if (isNear) 0.36f else 0.42f
        val yFrac = yRangeTop + rng.nextFloat() * yRangeSpan
        val speed = (if (isNear) 0.0046f else 0.0024f) + rng.nextFloat() * 0.0018f
        val baseAlpha = alphaMin + rng.nextFloat() * (alphaMax - alphaMin)

        val puffCount = if (ultraLight) 3 else if (isHeavy) 5 else 4
        val widthBase = if (isHeavy) 0.17f else 0.12f
        val heightBase = if (condition == DomainWeatherCondition.FOG) 0.09f else if (isHeavy) 0.10f else 0.075f
        val puffs = List(puffCount) { pIdx ->
            val t = if (puffCount <= 1) 0f else (pIdx / (puffCount - 1f)) * 2f - 1f // -1..+1
            val isUnderside = pIdx == puffCount - 1 && puffCount >= 3
            CloudPuffSpec(
                offsetXFraction = t * widthBase * (0.72f + rng.nextFloat() * 0.38f),
                offsetYFraction = if (isUnderside) {
                    heightBase * 0.24f
                } else {
                    (abs(t) * 0.18f - 0.12f) * heightBase + (rng.nextFloat() - 0.5f) * 0.015f
                },
                radiusXFraction = widthBase * (0.72f + (1f - abs(t) * 0.35f) * 0.55f),
                radiusYFraction = heightBase * (0.68f + (1f - abs(t) * 0.32f) * 0.48f),
                alphaScale = if (isUnderside) 0.72f else (0.78f + (1f - abs(t)) * 0.26f),
                useShadeTone = isUnderside || (isHeavy && pIdx % 2 == 1),
            )
        }

        return SkyCloudSpec(
            startXFraction = startX,
            yFraction = yFrac,
            speedPerSec = speed,
            baseAlpha = baseAlpha,
            layerIndex = layerIndex,
            puffs = puffs,
        )
    }

    for (i in 0 until farCount) {
        result.add(makeCloud(layerIndex = 0, slotIndex = i, totalInLayer = farCount))
    }
    for (i in 0 until nearCount) {
        result.add(makeCloud(layerIndex = 1, slotIndex = i, totalInLayer = nearCount))
    }
    return result
}

private data class Quad(
    val farCount: Int,
    val nearCount: Int,
    val alphaMin: Float,
    val alphaMax: Float,
)

private fun buildMinimalRainStreaks(
    isStorm: Boolean,
    ultraLight: Boolean,
): List<SkyRainStreak> {
    val rng = Random(3917)
    val farCount = when {
        ultraLight -> 12
        isStorm -> 26
        else -> 20
    }
    val nearCount = when {
        ultraLight -> 10
        isStorm -> 24
        else -> 16
    }
    val result = ArrayList<SkyRainStreak>(farCount + nearCount)
    repeat(farCount) {
        result.add(
            SkyRainStreak(
                xFraction = rng.nextFloat() * 1.16f - 0.04f,
                yOffset = rng.nextFloat() * 1.24f,
                lengthFraction = 0.036f + rng.nextFloat() * 0.024f,
                speedPerSec = 0.62f + rng.nextFloat() * 0.24f,
                strokeDp = 0.75f + rng.nextFloat() * 0.25f,
                alpha = 0.11f + rng.nextFloat() * 0.09f,
                slantRatio = if (isStorm) 0.24f else 0.19f,
            ),
        )
    }
    repeat(nearCount) {
        result.add(
            SkyRainStreak(
                xFraction = rng.nextFloat() * 1.16f - 0.04f,
                yOffset = rng.nextFloat() * 1.24f,
                lengthFraction = 0.062f + rng.nextFloat() * 0.038f,
                speedPerSec = 0.94f + rng.nextFloat() * 0.36f,
                strokeDp = 1.05f + rng.nextFloat() * 0.40f,
                alpha = 0.19f + rng.nextFloat() * 0.13f,
                slantRatio = if (isStorm) 0.27f else 0.22f,
            ),
        )
    }
    return result
}

private fun buildMinimalSnowFlakes(ultraLight: Boolean): List<SkySnowFlake> {
    val rng = Random(4621)
    val farCount = if (ultraLight) 11 else 22
    val nearCount = if (ultraLight) 9 else 18
    val result = ArrayList<SkySnowFlake>(farCount + nearCount)
    repeat(farCount) {
        result.add(
            SkySnowFlake(
                xFraction = rng.nextFloat(),
                yOffset = rng.nextFloat() * 1.12f,
                radiusDp = 1.15f + rng.nextFloat() * 1.05f,
                speedPerSec = 0.020f + rng.nextFloat() * 0.016f,
                driftAmplitudeFraction = 0.010f + rng.nextFloat() * 0.014f,
                driftFreqRad = 0.35f + rng.nextFloat() * 0.35f,
                phaseRad = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.18f + rng.nextFloat() * 0.14f,
            ),
        )
    }
    repeat(nearCount) {
        result.add(
            SkySnowFlake(
                xFraction = rng.nextFloat(),
                yOffset = rng.nextFloat() * 1.12f,
                radiusDp = 2.0f + rng.nextFloat() * 1.7f,
                speedPerSec = 0.038f + rng.nextFloat() * 0.028f,
                driftAmplitudeFraction = 0.016f + rng.nextFloat() * 0.024f,
                driftFreqRad = 0.52f + rng.nextFloat() * 0.48f,
                phaseRad = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.32f + rng.nextFloat() * 0.24f,
            ),
        )
    }
    return result
}
