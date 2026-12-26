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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.wallpaper.WeatherCondition
import io.pureg.launcher.feature.wallpaper.data.CustomPhotoProcessor
import io.pureg.launcher.feature.wallpaper.domain.CustomPhotoWeatherIntensity
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.weather.WeatherState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

private val NightDimmingColor = Color(0xFF0A1529)
private const val NIGHT_DIMMING_ALPHA = 0.20f
private const val ULTRA_LIGHT_FRAME_INTERVAL_NANOS = 40_000_000L // ~25 fps em modo ultraLight

private data class RainStreak(
    val xFraction: Float,
    val yOffset: Float,
    val lengthFraction: Float,
    val speedPerSec: Float,
    val strokeDp: Float,
    val alpha: Float,
    val slantRatio: Float,
)

private data class SnowFlake(
    val xFraction: Float,
    val yOffset: Float,
    val radiusDp: Float,
    val speedPerSec: Float,
    val driftAmplitudeFraction: Float,
    val driftFreqRad: Float,
    val phaseRad: Float,
    val alpha: Float,
)

/**
 * Camada visual de Foto Personalizada com meteorologia subtil ao estilo Google Pixel
 * (sem `sky_mask` nem `water_mask`):
 * - Carrega `filesDir/wallpapers/custom_photo.webp` com invalidação por [photoUpdatedAt];
 * - Aplica efeitos atmosféricos discretos conforme [WeatherState] e [DayPeriod];
 * - Aplica véu azul-noite suave em [DayPeriod.NIGHT] quando [nightDimmingEnabled] está ativo;
 * - Adapta os *scrims* superior e inferior automaticamente a [topLuma] e [bottomLuma];
 * - Respeita `ultraLight` (metade das partículas ou atmosfera estática leve).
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
    extraScrimAlpha: Float = 0f,
    extraScrimAlphaProvider: (() -> Float)? = null,
    showReadabilityScrim: Boolean = true,
    onPhotoInvalid: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val profile = LocalPerformanceProfile.current
    val ultraLight = profile.ultraLightActive
    val latestOnPhotoInvalid by rememberUpdatedState(onPhotoInvalid)

    val photoBitmap by rememberCustomPhotoImageBitmap(
        photoUpdatedAt = photoUpdatedAt,
        maxWidthPx = profile.maxWallpaperWidthPx,
        maxHeightPx = profile.maxWallpaperHeightPx,
        preferRgb565 = profile.preferRgb565,
        onInvalid = { latestOnPhotoInvalid() },
    )

    val condition = weatherState.condition
    val isDaytime = dayPeriod != DayPeriod.NIGHT
    val isNight = dayPeriod == DayPeriod.NIGHT
    val weatherActive = weatherIntensity != CustomPhotoWeatherIntensity.OFF

    val needsContinuousClock = weatherActive && when (condition) {
        WeatherCondition.RAIN,
        WeatherCondition.STORM,
        WeatherCondition.SNOW,
        -> true
        WeatherCondition.CLEAR,
        WeatherCondition.PARTLY_CLOUDY,
        WeatherCondition.CLOUDY,
        WeatherCondition.FOG,
        -> !ultraLight
    }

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
                    } else if (!ultraLight || (frameNanos - lastEmitNanos) >= ULTRA_LIGHT_FRAME_INTERVAL_NANOS) {
                        val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                        elapsedSeconds = (elapsedSeconds + dt) % 3600f
                        lastNanos = frameNanos
                        lastEmitNanos = frameNanos
                    }
                }
            }
        }
    }

    // Clarão atmosférico breve e suave junto à margem superior em trovoada.
    val stormFlashAlpha = remember { Animatable(0f) }
    var stormFlashX by remember { mutableFloatStateOf(0.55f) }
    val isStormActive = weatherActive && condition == WeatherCondition.STORM

    LaunchedEffect(isStormActive, weatherIntensity, ultraLight, lifecycleOwner) {
        if (!isStormActive) {
            stormFlashAlpha.snapTo(0f)
            return@LaunchedEffect
        }
        val peakAlpha = when {
            ultraLight -> 0.22f
            weatherIntensity == CustomPhotoWeatherIntensity.NORMAL -> 0.42f
            else -> 0.28f
        }
        val rng = Random(4207)
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val waitMs = if (ultraLight) {
                    rng.nextLong(8_500L, 15_000L)
                } else {
                    rng.nextLong(5_500L, 11_500L)
                }
                delay(waitMs)
                stormFlashX = 0.20f + rng.nextFloat() * 0.60f
                stormFlashAlpha.animateTo(peakAlpha, animationSpec = tween(durationMillis = 55))
                stormFlashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 260))
                if (!ultraLight && rng.nextFloat() < 0.35f) {
                    delay(110L)
                    stormFlashAlpha.animateTo(peakAlpha * 0.62f, animationSpec = tween(durationMillis = 45))
                    stormFlashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 300))
                }
            }
        }
    }

    val rainStreaks = remember(weatherIntensity, ultraLight) {
        buildRainStreaks(weatherIntensity, ultraLight)
    }
    val snowFlakes = remember(weatherIntensity, ultraLight) {
        buildSnowFlakes(weatherIntensity, ultraLight)
    }
    val beamPath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF090C12)),
    ) {
        // 1. Foto personalizada com ContentScale.Crop
        photoBitmap?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = if (ultraLight) FilterQuality.Low else FilterQuality.Medium,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 2. Véu noturno suave + scrims adaptativos de legibilidade (topo e base)
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val nightActive = nightDimmingEnabled && isNight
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
                        if (nightActive) {
                            drawRect(color = NightDimmingColor.copy(alpha = NIGHT_DIMMING_ALPHA))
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

        // 3. Camada atmosférica meteorológica subtil (estilo Pixel)
        if (weatherActive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (condition) {
                    WeatherCondition.CLEAR -> {
                        if (isDaytime) {
                            drawSolarGlowOverlay(
                                dayPeriod = dayPeriod,
                                intensity = weatherIntensity,
                                timeSec = elapsedSeconds,
                                strengthScale = 1f,
                                beamPath = beamPath,
                            )
                        }
                    }

                    WeatherCondition.PARTLY_CLOUDY -> {
                        if (isDaytime) {
                            drawSolarGlowOverlay(
                                dayPeriod = dayPeriod,
                                intensity = weatherIntensity,
                                timeSec = elapsedSeconds,
                                strengthScale = 0.52f,
                                beamPath = beamPath,
                            )
                        }
                        drawEdgeMistOverlay(
                            intensity = weatherIntensity,
                            timeSec = elapsedSeconds,
                            densityScale = 0.45f,
                            isNight = isNight,
                        )
                    }

                    WeatherCondition.CLOUDY -> {
                        drawEdgeMistOverlay(
                            intensity = weatherIntensity,
                            timeSec = elapsedSeconds,
                            densityScale = 0.72f,
                            isNight = isNight,
                        )
                    }

                    WeatherCondition.FOG -> {
                        drawEdgeMistOverlay(
                            intensity = weatherIntensity,
                            timeSec = elapsedSeconds,
                            densityScale = 1.15f,
                            isNight = isNight,
                        )
                    }

                    WeatherCondition.RAIN -> {
                        drawCoolRainWash(
                            intensity = weatherIntensity,
                            isStorm = false,
                        )
                        drawRainStreaks(
                            streaks = rainStreaks,
                            timeSec = elapsedSeconds,
                        )
                    }

                    WeatherCondition.STORM -> {
                        drawCoolRainWash(
                            intensity = weatherIntensity,
                            isStorm = true,
                        )
                        drawRainStreaks(
                            streaks = rainStreaks,
                            timeSec = elapsedSeconds,
                        )
                        val flash = stormFlashAlpha.value
                        if (flash > 0.005f) {
                            drawStormTopFlash(
                                flashAlpha = flash,
                                horizontalFraction = stormFlashX,
                            )
                        }
                    }

                    WeatherCondition.SNOW -> {
                        drawSnowFlakes(
                            flakes = snowFlakes,
                            timeSec = elapsedSeconds,
                        )
                    }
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
    onInvalid: () -> Unit,
): androidx.compose.runtime.State<ImageBitmap?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf<ImageBitmap?>(null) }
    val latestOnInvalid by rememberUpdatedState(onInvalid)

    LaunchedEffect(photoUpdatedAt, maxWidthPx, maxHeightPx, preferRgb565) {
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

    val origin = Offset(x = size.width * 0.88f, y = -size.height * 0.04f)
    val baseRadius = max(size.width, size.height) * (if (isNormal) 0.58f else 0.44f) * breathe
    val peakAlpha = (if (isNormal) 0.30f else 0.22f) * strengthScale

    // Brilho solar difuso sem disco sólido, em BlendMode.Screen.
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

    // Em NORMAL, 2 feixes suaves diagonais vindos do canto superior.
    if (isNormal) {
        val beamShimmer1 = 0.88f + 0.12f * sin(timeSec * 0.35f)
        val beamShimmer2 = 0.88f + 0.12f * sin(timeSec * 0.28f + 1.8f)
        drawSoftSunBeam(
            path = beamPath,
            origin = origin,
            farStart = Offset(size.width * 0.38f, size.height * 0.64f),
            farEnd = Offset(size.width * 0.56f, size.height * 0.72f),
            color = baseColor.copy(alpha = 0.11f * strengthScale * beamShimmer1),
        )
        drawSoftSunBeam(
            path = beamPath,
            origin = origin,
            farStart = Offset(size.width * 0.60f, size.height * 0.74f),
            farEnd = Offset(size.width * 0.78f, size.height * 0.80f),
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

private fun DrawScope.drawCoolRainWash(
    intensity: CustomPhotoWeatherIntensity,
    isStorm: Boolean,
) {
    val alpha = when {
        isStorm && intensity == CustomPhotoWeatherIntensity.NORMAL -> 0.15f
        isStorm -> 0.10f
        intensity == CustomPhotoWeatherIntensity.NORMAL -> 0.11f
        else -> 0.07f
    }
    drawRect(color = Color(0xFF152942).copy(alpha = alpha))
}

private fun DrawScope.drawRainStreaks(
    streaks: List<RainStreak>,
    timeSec: Float,
) {
    val w = size.width
    val h = size.height
    val strokeColor = Color(0xFFDCEBFF)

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

private fun DrawScope.drawStormTopFlash(
    flashAlpha: Float,
    horizontalFraction: Float,
) {
    val center = Offset(x = size.width * horizontalFraction, y = -size.height * 0.04f)
    val radius = size.width * 0.58f
    drawRect(
        brush = Brush.radialGradient(
            0.00f to Color(0xFFEAF3FF).copy(alpha = flashAlpha),
            0.40f to Color(0xFFC5DCFF).copy(alpha = flashAlpha * 0.48f),
            0.78f to Color(0xFF9AC0F5).copy(alpha = flashAlpha * 0.10f),
            1.00f to Color.Transparent,
            center = center,
            radius = radius,
        ),
        size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.46f),
        blendMode = BlendMode.Screen,
    )
}

private fun DrawScope.drawSnowFlakes(
    flakes: List<SnowFlake>,
    timeSec: Float,
) {
    val w = size.width
    val h = size.height
    val flakeColor = Color(0xFFF3F8FF)

    for (i in flakes.indices) {
        val f = flakes[i]
        val yCycle = (f.yOffset + timeSec * f.speedPerSec) % 1.12f
        val cy = (yCycle - 0.06f) * h
        val driftX = sin(timeSec * f.driftFreqRad + f.phaseRad) * f.driftAmplitudeFraction * w
        val cx = ((f.xFraction * w + driftX) % w + w) % w
        val radiusPx = f.radiusDp.dp.toPx()

        // Halo suave exterior + núcleo translúcido sem alocações por frame.
        drawCircle(
            color = flakeColor.copy(alpha = f.alpha * 0.30f),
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

private fun DrawScope.drawEdgeMistOverlay(
    intensity: CustomPhotoWeatherIntensity,
    timeSec: Float,
    densityScale: Float,
    isNight: Boolean,
) {
    val isNormal = intensity == CustomPhotoWeatherIntensity.NORMAL
    val baseAlpha = (if (isNormal) 0.18f else 0.12f) * densityScale
    val mistColor = if (isNight) Color(0xFF8EA8C8) else Color(0xFFDDE7F2)
    val drift1 = sin(timeSec * 0.11f) * size.width * 0.04f
    val drift2 = sin(timeSec * 0.08f + 2.1f) * size.width * 0.04f

    // Névoa lateral esquerda
    drawRect(
        brush = Brush.radialGradient(
            0.00f to mistColor.copy(alpha = baseAlpha),
            0.55f to mistColor.copy(alpha = baseAlpha * 0.38f),
            1.00f to Color.Transparent,
            center = Offset(x = -size.width * 0.04f + drift1, y = size.height * 0.62f),
            radius = size.width * 0.46f,
        ),
    )

    // Névoa lateral direita
    drawRect(
        brush = Brush.radialGradient(
            0.00f to mistColor.copy(alpha = baseAlpha * 0.92f),
            0.55f to mistColor.copy(alpha = baseAlpha * 0.34f),
            1.00f to Color.Transparent,
            center = Offset(x = size.width * 1.04f + drift2, y = size.height * 0.58f),
            radius = size.width * 0.44f,
        ),
    )

    // Névoa translúcida na margem inferior
    drawRect(
        brush = Brush.radialGradient(
            0.00f to mistColor.copy(alpha = baseAlpha * 0.85f),
            0.58f to mistColor.copy(alpha = baseAlpha * 0.30f),
            1.00f to Color.Transparent,
            center = Offset(x = size.width * 0.50f - drift1 * 0.6f, y = size.height * 1.08f),
            radius = size.width * 0.62f,
        ),
    )
}

private fun buildRainStreaks(
    intensity: CustomPhotoWeatherIntensity,
    ultraLight: Boolean,
): List<RainStreak> {
    if (intensity == CustomPhotoWeatherIntensity.OFF) return emptyList()
    val rng = Random(1903)
    val result = ArrayList<RainStreak>(48)

    if (intensity == CustomPhotoWeatherIntensity.SUBTLE) {
        val count = if (ultraLight) 13 else 26
        repeat(count) {
            result.add(
                RainStreak(
                    xFraction = rng.nextFloat() * 1.16f - 0.04f,
                    yOffset = rng.nextFloat() * 1.24f,
                    lengthFraction = 0.045f + rng.nextFloat() * 0.035f,
                    speedPerSec = 0.72f + rng.nextFloat() * 0.34f,
                    strokeDp = 0.9f + rng.nextFloat() * 0.35f,
                    alpha = 0.16f + rng.nextFloat() * 0.12f,
                    slantRatio = 0.22f,
                ),
            )
        }
    } else {
        // 2 profundidades em NORMAL: fundo (longe) + frente (perto)
        val farCount = if (ultraLight) 12 else 24
        val nearCount = if (ultraLight) 11 else 22
        repeat(farCount) {
            result.add(
                RainStreak(
                    xFraction = rng.nextFloat() * 1.16f - 0.04f,
                    yOffset = rng.nextFloat() * 1.24f,
                    lengthFraction = 0.036f + rng.nextFloat() * 0.024f,
                    speedPerSec = 0.62f + rng.nextFloat() * 0.22f,
                    strokeDp = 0.8f + rng.nextFloat() * 0.25f,
                    alpha = 0.12f + rng.nextFloat() * 0.09f,
                    slantRatio = 0.20f,
                ),
            )
        }
        repeat(nearCount) {
            result.add(
                RainStreak(
                    xFraction = rng.nextFloat() * 1.16f - 0.04f,
                    yOffset = rng.nextFloat() * 1.24f,
                    lengthFraction = 0.065f + rng.nextFloat() * 0.040f,
                    speedPerSec = 0.96f + rng.nextFloat() * 0.38f,
                    strokeDp = 1.15f + rng.nextFloat() * 0.45f,
                    alpha = 0.22f + rng.nextFloat() * 0.14f,
                    slantRatio = 0.24f,
                ),
            )
        }
    }
    return result
}

private fun buildSnowFlakes(
    intensity: CustomPhotoWeatherIntensity,
    ultraLight: Boolean,
): List<SnowFlake> {
    if (intensity == CustomPhotoWeatherIntensity.OFF) return emptyList()
    val rng = Random(2719)
    val result = ArrayList<SnowFlake>(44)

    if (intensity == CustomPhotoWeatherIntensity.SUBTLE) {
        val count = if (ultraLight) 12 else 24
        repeat(count) {
            result.add(
                SnowFlake(
                    xFraction = rng.nextFloat(),
                    yOffset = rng.nextFloat() * 1.12f,
                    radiusDp = 1.5f + rng.nextFloat() * 1.6f,
                    speedPerSec = 0.032f + rng.nextFloat() * 0.026f,
                    driftAmplitudeFraction = 0.012f + rng.nextFloat() * 0.018f,
                    driftFreqRad = 0.45f + rng.nextFloat() * 0.45f,
                    phaseRad = rng.nextFloat() * (2f * PI.toFloat()),
                    alpha = 0.26f + rng.nextFloat() * 0.20f,
                ),
            )
        }
    } else {
        // 2 camadas em NORMAL: flocos distantes lentos + flocos próximos suaves
        val farCount = if (ultraLight) 11 else 22
        val nearCount = if (ultraLight) 10 else 20
        repeat(farCount) {
            result.add(
                SnowFlake(
                    xFraction = rng.nextFloat(),
                    yOffset = rng.nextFloat() * 1.12f,
                    radiusDp = 1.2f + rng.nextFloat() * 1.1f,
                    speedPerSec = 0.022f + rng.nextFloat() * 0.018f,
                    driftAmplitudeFraction = 0.010f + rng.nextFloat() * 0.014f,
                    driftFreqRad = 0.35f + rng.nextFloat() * 0.35f,
                    phaseRad = rng.nextFloat() * (2f * PI.toFloat()),
                    alpha = 0.20f + rng.nextFloat() * 0.14f,
                ),
            )
        }
        repeat(nearCount) {
            result.add(
                SnowFlake(
                    xFraction = rng.nextFloat(),
                    yOffset = rng.nextFloat() * 1.12f,
                    radiusDp = 2.1f + rng.nextFloat() * 1.8f,
                    speedPerSec = 0.042f + rng.nextFloat() * 0.030f,
                    driftAmplitudeFraction = 0.018f + rng.nextFloat() * 0.024f,
                    driftFreqRad = 0.55f + rng.nextFloat() * 0.50f,
                    phaseRad = rng.nextFloat() * (2f * PI.toFloat()),
                    alpha = 0.34f + rng.nextFloat() * 0.24f,
                ),
            )
        }
    }
    return result
}
