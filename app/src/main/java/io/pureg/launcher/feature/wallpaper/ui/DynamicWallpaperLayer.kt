package io.pureg.launcher.feature.wallpaper.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.State
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.wallpaper.domain.CelestialStage
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition
import io.pureg.launcher.ui.glass.rememberAntiBandingNoiseBrush
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Camada de wallpaper fotorrealista otimizada para Android TV / Google TV:
 * - Pré-compõe em background (Dispatchers.Default) toda a cena estática (paisagem + Sol/Lua +
 *   máscaras sky/water + atmosfera + scrim + ruído anti-banding) num único [ImageBitmap] cacheado;
 * - Durante a navegação D-Pad na TV desenha apenas 1 textura única (0 FBOs Offscreen por frame);
 * - Clarões de trovoada só alocam camadas/Canvas durante o flash ativo e pausam em background.
 */
@Composable
fun DynamicWallpaperLayer(
    scene: ResolvedWallpaperScene,
    extraScrimAlpha: Float = 0f,
    extraScrimAlphaProvider: (() -> Float)? = null,
    showReadabilityScrim: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val profile = LocalPerformanceProfile.current
    val baseConfig = if (profile.preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
    val useLowGpuFootprint = profile.ultraLightActive || profile.isLowRamHardware
    val wallpaperFilterQuality = resolveWallpaperFilterQuality(profile.ultraLightActive)
    val skyMaskBitmap = rememberMaskImageBitmap(
        uri = scene.skyMaskUri,
        reduceSampleSize = useLowGpuFootprint,
    )
    val waterMaskBitmap = if (!useLowGpuFootprint || scene.isStormActive) {
        rememberMaskImageBitmap(
            uri = scene.waterMaskUri,
            reduceSampleSize = useLowGpuFootprint,
        )
    } else {
        null
    }
    val noiseBrush = rememberAntiBandingNoiseBrush()
    val skyFramingProgress = 0f

    val targetWidthPx = if (useLowGpuFootprint) 1280 else profile.maxWallpaperWidthPx.coerceAtMost(1920)
    val targetHeightPx = if (useLowGpuFootprint) 720 else profile.maxWallpaperHeightPx.coerceAtMost(1080)
    val isSkyMaskReady = scene.skyMaskUri == null || skyMaskBitmap != null
    val scheme = LocalPureGVisualScheme.current
    val readabilityScrimColor = scheme.readabilityScrim
    val isGlassDay = scheme.profile.isGlass && scheme.isDay

    val recycleScope = rememberCoroutineScope()
    var bakedWallpaper by remember { mutableStateOf<BakedWallpaperHolder?>(null) }
    var fadingOutHolder by remember { mutableStateOf<BakedWallpaperHolder?>(null) }
    val stageCrossfade = remember { Animatable(1f) }

    DisposableEffect(Unit) {
        onDispose {
            val toRelease = bakedWallpaper
            val toReleaseFading = fadingOutHolder
            bakedWallpaper = null
            fadingOutHolder = null
            if (toRelease != null) {
                scheduleSafeBitmapRecycle(toRelease.androidBitmap)
            }
            if (toReleaseFading != null) {
                scheduleSafeBitmapRecycle(toReleaseFading.androidBitmap)
            }
        }
    }

    val sun = scene.celestial.sun
    val moon = scene.celestial.moon
    LaunchedEffect(
        scene.primaryImageUri,
        scene.foregroundMaskUri,
        sun.stage,
        sun.isVisible,
        sun.x,
        sun.y,
        sun.alpha,
        sun.colorArgb,
        moon.stage,
        moon.isVisible,
        moon.x,
        moon.y,
        moon.alpha,
        moon.phaseIndex,
        moon.illuminationFraction,
        scene.isFallbackAsset,
        scene.period,
        scene.condition,
        scene.cloudCoverPercent,
        scene.showWaterReflection,
        scene.reflectionX,
        scene.reflectionColorArgb,
        scene.reflectionAlpha,
        targetWidthPx,
        targetHeightPx,
        baseConfig,
        profile.ultraLightActive,
        useLowGpuFootprint,
        isSkyMaskReady,
        skyMaskBitmap,
        waterMaskBitmap,
        noiseBrush != null,
    ) {
        if (!isSkyMaskReady) return@LaunchedEffect
        val composed = withContext(Dispatchers.Default) {
            bakeStaticWallpaperBitmap(
                context = context,
                scene = scene,
                targetW = targetWidthPx,
                targetH = targetHeightPx,
                outputConfig = baseConfig,
                ultraLightActive = profile.ultraLightActive,
                useLowGpuFootprint = useLowGpuFootprint,
                skyMaskBitmap = skyMaskBitmap,
                waterMaskBitmap = waterMaskBitmap,
                noiseBrush = noiseBrush,
            )
        }
        if (composed != null) {
            val previous = bakedWallpaper
            bakedWallpaper = composed
            if (previous != null && previous.androidBitmap !== composed.androidBitmap) {
                if (!profile.ultraLightActive) {
                    try {
                        // Transição suave apenas quando a cena/patamar muda: o bake anterior
                        // fica por baixo e a nova textura faz fade-in (0 invalidações por frame
                        // fora da fase Draw, sem re-render contínuo).
                        fadingOutHolder = previous
                        stageCrossfade.snapTo(0f)
                        stageCrossfade.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                        )
                    } finally {
                        fadingOutHolder = null
                        scheduleSafeBitmapRecycle(previous.androidBitmap)
                    }
                } else {
                    recycleScope.launch {
                        // Aguarda 2 frames de composição + drenagem do RenderThread antes de reciclar,
                        // garantindo 0 risco de "Canvas: trying to use a recycled bitmap".
                        withContext(NonCancellable) {
                            runCatching { withFrameNanos { } }
                            runCatching { withFrameNanos { } }
                            delay(120L)
                            if (!previous.androidBitmap.isRecycled) {
                                previous.androidBitmap.recycle()
                            }
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.surface)
            .graphicsLayer {
                if (skyFramingProgress > 0.001f) {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    val s = 1f + 0.92f * skyFramingProgress
                    scaleX = s
                    scaleY = s
                }
            },
    ) {
        val fadeFrom = fadingOutHolder
        if (fadeFrom != null && !fadeFrom.androidBitmap.isRecycled) {
            Image(
                bitmap = fadeFrom.imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = wallpaperFilterQuality,
                modifier = Modifier.fillMaxSize(),
            )
        }
        val activeHolder = bakedWallpaper
        if (activeHolder != null && !activeHolder.androidBitmap.isRecycled) {
            Image(
                bitmap = activeHolder.imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = wallpaperFilterQuality,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = stageCrossfade.value },
            )
        }

        // Scrim de transição desenhado exclusivamente na fase Draw (drawBehind), evitando
        // invalidar o bitmap pré-composto ou recompor o host durante transições (PERF-04).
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
                            isGlassDay -> (raw * 0.55f).coerceIn(0f, 0.36f)
                            isLightScrim -> (raw * 0.30f).coerceIn(0f, 0.16f)
                            else -> raw
                        }
                        if (alpha > 0f) {
                            drawRect(color = readabilityScrimColor.copy(alpha = alpha))
                        }
                    },
            )
        }

        // Relâmpago (apenas em STORM_DRY ou STORM_WET, pausável em background)
        if (scene.isStormActive) {
            StormLightningLayer(
                flashImageUri = scene.flashImageUri,
                targetWidthPx = targetWidthPx,
                targetHeightPx = targetHeightPx,
                baseConfig = baseConfig,
                allowRgb565 = profile.preferRgb565,
                allowHardware = !profile.ultraLightActive,
                ultraLightActive = profile.ultraLightActive,
                skyMaskBitmap = skyMaskBitmap,
                waterMaskBitmap = waterMaskBitmap,
            )
        }
    }
}

private class BakedWallpaperHolder(
    val androidBitmap: Bitmap,
    val imageBitmap: ImageBitmap,
)

private val sharedMainRecycleHandler by lazy(LazyThreadSafetyMode.NONE) {
    android.os.Handler(android.os.Looper.getMainLooper())
}

private fun scheduleSafeBitmapRecycle(bitmap: Bitmap) {
    if (bitmap.isRecycled) return
    sharedMainRecycleHandler.postDelayed(
        {
            if (!bitmap.isRecycled) {
                bitmap.recycle()
            }
        },
        180L,
    )
}

private fun bakeStaticWallpaperBitmap(
    context: Context,
    scene: ResolvedWallpaperScene,
    targetW: Int,
    targetH: Int,
    outputConfig: Bitmap.Config,
    ultraLightActive: Boolean,
    useLowGpuFootprint: Boolean,
    skyMaskBitmap: ImageBitmap?,
    waterMaskBitmap: ImageBitmap?,
    noiseBrush: ShaderBrush?,
): BakedWallpaperHolder? {
    var outAndroid: Bitmap? = null
    var baseAndroid: Bitmap? = null
    var celestialAndroid: Bitmap? = null
    var foregroundMaskAndroid: Bitmap? = null
    var atmoAndroid: Bitmap? = null
    var waterAndroid: Bitmap? = null
    var succeeded = false
    val wallpaperFilterQuality = resolveWallpaperFilterQuality(ultraLightActive)

    return try {
        val w = targetW.coerceAtLeast(320)
        val h = targetH.coerceAtLeast(180)
        val sizeF = androidx.compose.ui.geometry.Size(w.toFloat(), h.toFloat())
        // Wallpaper pré-composto é 100% opaco: respeita RGB_565 quando `preferRgb565` está ativo (poupa 50% de RAM).
        val targetBitmap = Bitmap.createBitmap(w, h, outputConfig).also { outAndroid = it }
        val outImage = targetBitmap.asImageBitmap()
        val drawScope = CanvasDrawScope()

        baseAndroid = decodeScaledBitmapFromUri(
            context = context,
            uri = scene.primaryImageUri,
            reqWidth = w,
            reqHeight = h,
            preferredConfig = outputConfig,
        )

        val sun = scene.celestial.sun
        val moon = scene.celestial.moon
        val hasSun = sun.isVisible && sun.alpha > 0.01f
        val hasMoon = scene.period == DayPeriod.NIGHT &&
            (scene.condition == WeatherCondition.CLEAR || scene.condition == WeatherCondition.PARTLY_CLOUDY) &&
            moon.isVisible &&
            moon.alpha > 0.005f &&
            moon.phaseIndex > 0

        drawScope.draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = ComposeCanvas(outImage),
            size = sizeF,
        ) {
            val fallbackBg = when (scene.period) {
                DayPeriod.DAY -> Color(0xFFB8D4EA)
                DayPeriod.SUNRISE, DayPeriod.SUNSET -> Color(0xFF283044)
                DayPeriod.NIGHT -> Color(0xFF090C11)
            }
            drawRect(color = fallbackBg)
            val baseBmp = baseAndroid
            if (baseBmp != null) {
                drawCenterCroppedImage(
                    src = baseBmp.asImageBitmap(),
                    dstW = w,
                    dstH = h,
                    filterQuality = wallpaperFilterQuality,
                )
                // Recicla a imagem base imediatamente após a cópia para outAndroid,
                // evitando empilhar 3 bitmaps full-screen simultâneos em RAM ([CRIT-06]).
                baseBmp.recycle()
                baseAndroid = null
            }

            // Sem escurecimento artificial noturno: preserva 100% a fotografia WebP original
            // (lua, reflexo natural na baía e luzes quentes da cabana/escadas/fogueira).

            // Banho de luz direcional alinhado ao patamar ativo: feixe quente à esquerda no
            // nascer, iluminação superior suave ao meio-dia, banho dourado à direita ao pôr do
            // sol; a intensidade já inclui a atenuação meteorológica (desaparece suavemente
            // sob chuva forte/tempestade/neve/nevoeiro denso).
            if (hasSun) {
                drawStageLightBath(
                    stage = sun.stage,
                    period = scene.period,
                    xNorm = sun.x,
                    intensity = sun.alpha,
                )
            }
            // Sem véu global de luar à noite: preserva pretos profundos do céu estrelado e da encosta na TV.

            // Sol (núcleo branco incandescente, coroa limpa e halo atmosférico largo em Screen)
            // e Lua procedural seletiva (exclusivamente em NIGHT + CLEAR/PARTLY_CLOUDY, nunca em
            // CLOUDY onde a foto já tem lua). Tudo recortado por skyMaskBitmap (BlendMode.DstIn).
            if (hasSun) {
                // Garante separação segura face à barra superior de abas no zénite (tal como a Lua).
                val sunYVisual = sun.y.coerceAtLeast(0.220f)
                // O bitmap temporário celBmp TEM de ser ARGB_8888 (precisa de canal alfa
                // para transparência e BlendMode.DstIn com skyMaskBitmap; em RGB_565 ficaria
                // preto opaco e taparia toda a paisagem em boxes <= 2 GB RAM).
                val celBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                    celestialAndroid = it
                }
                val celImg = celBmp.asImageBitmap()
                val celDraw = CanvasDrawScope()
                celDraw.draw(
                    density = Density(1f),
                    layoutDirection = LayoutDirection.Ltr,
                    canvas = ComposeCanvas(celImg),
                    size = sizeF,
                ) {
                    drawRealisticSun(
                        sunX = sun.x,
                        sunY = sunYVisual,
                        sunAlpha = sun.alpha,
                        period = scene.period,
                    )
                    if (skyMaskBitmap != null) {
                        drawImage(
                            image = skyMaskBitmap,
                            dstSize = IntSize(w, h),
                            blendMode = BlendMode.DstIn,
                            filterQuality = wallpaperFilterQuality,
                        )
                    }
                }
                // Composição Screen soma luminosidade ao céu azul sem criar auréola amarela/esverdeada.
                drawImage(
                    image = celImg,
                    dstSize = IntSize(w, h),
                    blendMode = BlendMode.Screen,
                )
                celBmp.recycle()
                celestialAndroid = null
            } else if (hasMoon) {
                // Posição visual ligeiramente recuada do topo no zénite para nunca colidir
                // com a barra superior de abas; sky_mask garante respeito pela cabana/montanhas.
                val moonYVisual = moon.y.coerceAtLeast(0.190f)
                val celBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                    celestialAndroid = it
                }
                val celImg = celBmp.asImageBitmap()
                val celDraw = CanvasDrawScope()
                celDraw.draw(
                    density = Density(1f),
                    layoutDirection = LayoutDirection.Ltr,
                    canvas = ComposeCanvas(celImg),
                    size = sizeF,
                ) {
                    drawRealisticProceduralMoon(
                        xNorm = moon.x,
                        yNorm = moonYVisual,
                        rotationDeg = moon.rotationDeg,
                        alpha = moon.alpha,
                        phaseIndex = moon.phaseIndex,
                        illumination = moon.illuminationFraction,
                        pathCache = MoonLitPathCache(),
                    )
                    if (skyMaskBitmap != null) {
                        drawImage(
                            image = skyMaskBitmap,
                            dstSize = IntSize(w, h),
                            blendMode = BlendMode.DstIn,
                            filterQuality = wallpaperFilterQuality,
                        )
                    }
                }
                drawImage(
                    image = celImg,
                    dstSize = IntSize(w, h),
                    blendMode = BlendMode.SrcOver,
                )
                celBmp.recycle()
                celestialAndroid = null
            }

            // Máscara explícita de primeiro plano quando não existe skyMaskBitmap
            val maskUri = scene.foregroundMaskUri
            if (skyMaskBitmap == null && maskUri != null) {
                val fgBmp = decodeScaledBitmapFromUri(context, maskUri, w, h)?.also {
                    foregroundMaskAndroid = it
                }
                if (fgBmp != null) {
                    drawCenterCroppedImage(
                        src = fgBmp.asImageBitmap(),
                        dstW = w,
                        dstH = h,
                        filterQuality = wallpaperFilterQuality,
                    )
                    fgBmp.recycle()
                    foregroundMaskAndroid = null
                }
            }

            // Ajuste atmosférico subtil em fallbacks
            if (scene.isFallbackAsset) {
                val overlayBrush = fallbackAtmosphereBrushFor(scene.condition)
                if (overlayBrush != null) {
                    if (scene.condition == WeatherCondition.FOG || useLowGpuFootprint || skyMaskBitmap == null) {
                        drawRect(brush = overlayBrush)
                    } else {
                        val atmoBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                            atmoAndroid = it
                        }
                        val atmoImg = atmoBmp.asImageBitmap()
                        CanvasDrawScope().draw(
                            density = Density(1f),
                            layoutDirection = LayoutDirection.Ltr,
                            canvas = ComposeCanvas(atmoImg),
                            size = sizeF,
                        ) {
                            drawRect(brush = overlayBrush)
                            drawImage(
                                image = skyMaskBitmap,
                                dstSize = IntSize(w, h),
                                blendMode = BlendMode.DstIn,
                                filterQuality = wallpaperFilterQuality,
                            )
                        }
                        drawImage(image = atmoImg, dstSize = IntSize(w, h))
                        atmoBmp.recycle()
                        atmoAndroid = null
                    }
                }
            }

            // Reflexo especular na água alinhado ao astro ativo: Sol durante o dia ou Lua
            // procedural em noites CLEAR / PARTLY_CLOUDY (em CLOUDY/ocluídas permanece desligado).
            val shouldDrawWaterReflection = !ultraLightActive &&
                scene.showWaterReflection &&
                scene.reflectionAlpha > 0.01f &&
                (scene.period != DayPeriod.NIGHT || hasMoon)
            if (shouldDrawWaterReflection) {
                val stageWidthScale = when (scene.activeCelestialStage) {
                    CelestialStage.RISE, CelestialStage.SET -> 1.5f
                    CelestialStage.EARLY, CelestialStage.LATE -> 1.15f
                    CelestialStage.ZENITH -> 0.85f
                }
                val isLunarReflection = scene.period == DayPeriod.NIGHT
                val reflectionColor = if (scene.period == DayPeriod.DAY) {
                    Color(0xFFFFF8E6)
                } else {
                    Color(scene.reflectionColorArgb)
                }
                if (useLowGpuFootprint || waterMaskBitmap == null) {
                    // Sem máscara aquática disponível, mantém o reflexo confinado à baía central
                    drawWaterShimmerReflection(
                        centerX = (scene.reflectionX * w).coerceIn(w * 0.28f, w * 0.56f),
                        topY = h * 0.445f,
                        bottomY = h * 0.675f,
                        baseColor = reflectionColor,
                        alpha = scene.reflectionAlpha * (if (useLowGpuFootprint) 0.72f else 1f),
                        widthScale = stageWidthScale.coerceAtMost(1.15f),
                        isLunar = isLunarReflection,
                    )
                } else {
                    val wBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                        waterAndroid = it
                    }
                    val wImg = wBmp.asImageBitmap()
                    CanvasDrawScope().draw(
                        density = Density(1f),
                        layoutDirection = LayoutDirection.Ltr,
                        canvas = ComposeCanvas(wImg),
                        size = sizeF,
                    ) {
                        drawWaterShimmerReflection(
                            centerX = (scene.reflectionX * w).coerceIn(w * 0.24f, w * 0.80f),
                            topY = h * 0.445f,
                            bottomY = h * 0.690f,
                            baseColor = reflectionColor,
                            alpha = scene.reflectionAlpha,
                            widthScale = stageWidthScale,
                            isLunar = isLunarReflection,
                        )
                        drawImage(
                            image = waterMaskBitmap,
                            dstSize = IntSize(w, h),
                            blendMode = BlendMode.DstIn,
                            filterQuality = wallpaperFilterQuality,
                        )
                    }
                    drawImage(
                        image = wImg,
                        dstSize = IntSize(w, h),
                        blendMode = BlendMode.Screen,
                    )
                    wBmp.recycle()
                    waterAndroid = null
                }
            }

            // Mantém o brilho 100% original da fotografia (idêntico ao Ecrã de Bloqueio),
            // aplicando apenas o ruído anti-banding 8-bit sem escurecer a imagem.
            if (noiseBrush != null) {
                drawRect(brush = noiseBrush)
            }
        }

        targetBitmap.prepareToDraw()
        succeeded = true
        BakedWallpaperHolder(androidBitmap = targetBitmap, imageBitmap = outImage)
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Throwable) {
        null
    } finally {
        if (!succeeded) {
            outAndroid?.takeIf { !it.isRecycled }?.recycle()
        }
        baseAndroid?.takeIf { !it.isRecycled }?.recycle()
        celestialAndroid?.takeIf { !it.isRecycled }?.recycle()
        foregroundMaskAndroid?.takeIf { !it.isRecycled }?.recycle()
        atmoAndroid?.takeIf { !it.isRecycled }?.recycle()
        waterAndroid?.takeIf { !it.isRecycled }?.recycle()
    }
}

private fun DrawScope.drawCenterCroppedImage(
    src: ImageBitmap,
    dstW: Int,
    dstH: Int,
    filterQuality: FilterQuality = FilterQuality.High,
    colorFilter: ColorFilter? = null,
) {
    val sw = src.width.toFloat().coerceAtLeast(1f)
    val sh = src.height.toFloat().coerceAtLeast(1f)
    val scale = max(dstW / sw, dstH / sh)
    val cropW = (dstW / scale).roundToInt().coerceIn(1, src.width)
    val cropH = (dstH / scale).roundToInt().coerceIn(1, src.height)
    val srcLeft = ((src.width - cropW) / 2).coerceAtLeast(0)
    val srcTop = ((src.height - cropH) / 2).coerceAtLeast(0)
    drawImage(
        image = src,
        srcOffset = IntOffset(srcLeft, srcTop),
        srcSize = IntSize(cropW, cropH),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(dstW, dstH),
        filterQuality = filterQuality,
        colorFilter = colorFilter,
    )
}

private data class SunAtmosphereKey(
    val widthPx: Int,
    val heightPx: Int,
    val sunX: Float,
    val sunY: Float,
    val sunAlpha: Float,
    val period: DayPeriod,
)

private class SunAtmosphereBrushes(
    val key: SunAtmosphereKey,
    val center: Offset,
    val outerRadius: Float,
    val outerBrush: Brush,
    val midRadius: Float,
    val midBrush: Brush,
    val rays: List<Triple<Offset, Offset, Brush>>,
    val rayStrokeWidth: Float,
    val diskRadius: Float,
    val diskBrush: Brush,
)

@Volatile
private var cachedSunBrushes: SunAtmosphereBrushes? = null

private fun DrawScope.drawRealisticSun(
    sunX: Float,
    sunY: Float,
    sunAlpha: Float,
    period: DayPeriod,
) {
    val key = SunAtmosphereKey(
        widthPx = size.width.roundToInt(),
        heightPx = size.height.roundToInt(),
        sunX = sunX,
        sunY = sunY,
        sunAlpha = sunAlpha,
        period = period,
    )
    val cached = cachedSunBrushes?.takeIf { it.key == key } ?: buildSunAtmosphereBrushes(key, size).also {
        cachedSunBrushes = it
    }

    drawCircle(
        brush = cached.outerBrush,
        radius = cached.outerRadius,
        center = cached.center,
        blendMode = BlendMode.Screen,
    )
    for ((p1, p2, brush) in cached.rays) {
        drawLine(
            brush = brush,
            start = p1,
            end = p2,
            strokeWidth = cached.rayStrokeWidth,
            cap = StrokeCap.Round,
            blendMode = BlendMode.Screen,
        )
    }
    drawCircle(
        brush = cached.midBrush,
        radius = cached.midRadius,
        center = cached.center,
        blendMode = BlendMode.Screen,
    )
    drawCircle(
        brush = cached.diskBrush,
        radius = cached.diskRadius,
        center = cached.center,
        blendMode = BlendMode.Screen,
    )
}

private fun buildSunAtmosphereBrushes(
    key: SunAtmosphereKey,
    size: androidx.compose.ui.geometry.Size,
): SunAtmosphereBrushes {
    val center = Offset(key.sunX * size.width, key.sunY * size.height)
    val isGoldenHour = key.period == DayPeriod.SUNRISE || key.period == DayPeriod.SUNSET

    // Durante o dia (mesmo com elevação solar baixa de inverno), núcleo branco puro,
    // coroa interna muito limpa e halo atmosférico largo e translúcido sem tons laranja/amarelo.
    // Tons quentes dourados ficam reservados exclusivamente a sunrise e sunset.
    val coreColor = if (isGoldenHour) Color(0xFFFFFDF8) else Color(0xFFFFFFFF)
    val coreMidColor = if (isGoldenHour) Color(0xFFFFF6E2) else Color(0xFFFFFFFF)
    val innerCorona = if (isGoldenHour) Color(0xFFFFECC2) else Color(0xFFFFFDF7)
    val outerHalo = if (isGoldenHour) Color(0xFFFFB463) else Color(0xFFFFF8E6)

    val minDim = size.minDimension
    val sunAlpha = key.sunAlpha.coerceIn(0f, 1f)

    // Halo atmosférico largo com queda exponencial suave (sem banding nem anéis escuros).
    val outerRadius = minDim * 0.24f
    val outerPeak = (if (isGoldenHour) 0.30f else 0.26f) * sunAlpha
    val outerBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0.00f to outerHalo.copy(alpha = outerPeak),
            0.22f to outerHalo.copy(alpha = outerPeak * 0.58f),
            0.45f to outerHalo.copy(alpha = outerPeak * 0.26f),
            0.72f to outerHalo.copy(alpha = outerPeak * 0.07f),
            1.00f to Color.Transparent,
        ),
        center = center,
        radius = outerRadius,
    )

    // Coroa interna compacta e luminosa, integrando o disco branco no céu azul.
    val midRadius = minDim * 0.088f
    val midPeak = (if (isGoldenHour) 0.76f else 0.78f) * sunAlpha
    val midBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0.00f to innerCorona.copy(alpha = midPeak),
            0.20f to innerCorona.copy(alpha = midPeak * 0.62f),
            0.44f to outerHalo.copy(alpha = midPeak * 0.26f),
            0.72f to outerHalo.copy(alpha = midPeak * 0.06f),
            1.00f to Color.Transparent,
        ),
        center = center,
        radius = midRadius,
    )

    // Raios de difração muito finos e subtis para dar naturalidade fotográfica sem mancha amarela.
    val rayLen = minDim * 0.085f
    val rayAlpha = (if (isGoldenHour) 0.14f else 0.10f) * sunAlpha
    val rays = (0 until 3).map { k ->
        val angleRad = Math.toRadians(15.0 + k * 60.0)
        val dx = (cos(angleRad) * rayLen).toFloat()
        val dy = (sin(angleRad) * rayLen).toFloat()
        val p1 = Offset(center.x - dx, center.y - dy)
        val p2 = Offset(center.x + dx, center.y + dy)
        val rayBrush = Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color.Transparent,
                0.36f to outerHalo.copy(alpha = rayAlpha * 0.28f),
                0.50f to coreColor.copy(alpha = rayAlpha),
                0.64f to outerHalo.copy(alpha = rayAlpha * 0.28f),
                1.00f to Color.Transparent,
            ),
            start = p1,
            end = p2,
        )
        Triple(p1, p2, rayBrush)
    }

    // Disco solar nítido e incandescente (nunca "gema de ovo" com anel laranja à volta).
    val diskRadius = minDim * 0.024f
    val diskPeak = ((if (isGoldenHour) 0.96f else 0.98f) * sunAlpha).coerceIn(0f, 0.98f)
    val diskBrush = Brush.radialGradient(
        colorStops = if (isGoldenHour) {
            arrayOf(
                0.00f to coreColor.copy(alpha = diskPeak),
                0.44f to coreMidColor.copy(alpha = diskPeak * 0.92f),
                0.72f to innerCorona.copy(alpha = diskPeak * 0.56f),
                0.90f to outerHalo.copy(alpha = diskPeak * 0.18f),
                1.00f to Color.Transparent,
            )
        } else {
            arrayOf(
                0.00f to coreColor.copy(alpha = diskPeak),
                0.50f to coreMidColor.copy(alpha = diskPeak * 0.96f),
                0.76f to innerCorona.copy(alpha = diskPeak * 0.62f),
                0.91f to outerHalo.copy(alpha = diskPeak * 0.22f),
                1.00f to Color.Transparent,
            )
        },
        center = center,
        radius = diskRadius,
    )
    return SunAtmosphereBrushes(
        key = key,
        center = center,
        outerRadius = outerRadius,
        outerBrush = outerBrush,
        midRadius = midRadius,
        midBrush = midBrush,
        rays = rays,
        rayStrokeWidth = (minDim * 0.0022f).coerceAtLeast(1.2f),
        diskRadius = diskRadius,
        diskBrush = diskBrush,
    )
}

private fun decodeScaledBitmapFromUri(
    context: Context,
    uri: String,
    reqWidth: Int,
    reqHeight: Int,
    preferredConfig: Bitmap.Config = Bitmap.Config.ARGB_8888,
): Bitmap? {
    if (uri.isBlank()) return null
    return runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openUriStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        var sample = 1
        if (srcW > reqWidth && srcH > reqHeight && reqWidth > 0 && reqHeight > 0) {
            while ((srcW / (sample * 2)) >= reqWidth && (srcH / (sample * 2)) >= reqHeight) {
                sample *= 2
            }
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = preferredConfig
        }
        openUriStream(context, uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
    }.getOrNull()
}

private fun openUriStream(context: Context, uri: String): java.io.InputStream? = when {
    uri.startsWith(ANDROID_ASSET_PREFIX) -> {
        context.assets.open(uri.removePrefix(ANDROID_ASSET_PREFIX))
    }
    uri.startsWith("file://") -> {
        Uri.parse(uri).path?.let { File(it).inputStream() }
    }
    else -> context.contentResolver.openInputStream(Uri.parse(uri))
}

private fun fallbackAtmosphereBrushFor(condition: WeatherCondition): Brush? = when (condition) {
    WeatherCondition.FOG -> Brush.verticalGradient(
        0.0f to Color(0xFFDCE3EA).copy(alpha = 0.24f),
        0.48f to Color(0xFFE6ECF2).copy(alpha = 0.34f),
        0.72f to Color(0xFFE6ECF2).copy(alpha = 0.16f),
        0.88f to Color.Transparent,
    )
    WeatherCondition.STORM_DRY,
    WeatherCondition.STORM_WET,
    -> Brush.verticalGradient(
        0.0f to Color(0xFF0A1220).copy(alpha = 0.42f),
        0.48f to Color(0xFF142033).copy(alpha = 0.22f),
        0.72f to Color.Transparent,
    )
    WeatherCondition.CLOUDY,
    WeatherCondition.RAIN,
    WeatherCondition.SNOW,
    -> Brush.verticalGradient(
        0.0f to Color(0xFF6B7B8E).copy(alpha = 0.22f),
        0.52f to Color(0xFF6B7B8E).copy(alpha = 0.10f),
        0.72f to Color.Transparent,
    )
    else -> null
}

/**
 * Banho de luz direcional sobre a paisagem, alinhado ao slot fixo do patamar ativo do Sol:
 * feixe quente rasante à esquerda no Nascer, iluminação superior suave ao Meio-dia e
 * banho dourado à direita no Pôr do sol. A intensidade já transporta a atenuação
 * meteorológica (nebulosidade/oclusão), pelo que os reflexos desaparecem suavemente
 * sob chuva forte, tempestade, neve cerrada ou nevoeiro denso.
 */
private fun DrawScope.drawStageLightBath(
    stage: CelestialStage,
    period: DayPeriod,
    xNorm: Float,
    intensity: Float,
) {
    val clamped = intensity.coerceIn(0f, 1f)
    if (clamped <= 0.01f) return
    val w = size.width
    val h = size.height
    val isGoldenHour = period == DayPeriod.SUNRISE || period == DayPeriod.SUNSET
    val (bathColor, edgeAlpha) = if (isGoldenHour) {
        Color(0xFFFFA852) to 0.22f
    } else {
        when (stage) {
            CelestialStage.ZENITH -> Color(0xFFFFF8EA) to 0.05f
            else -> Color(0xFFFFF8EA) to 0.07f
        }
    }
    val a = edgeAlpha * clamped
    when (stage) {
        CelestialStage.RISE -> {
            drawRect(
                brush = Brush.horizontalGradient(
                    0.0f to bathColor.copy(alpha = a),
                    0.42f to bathColor.copy(alpha = a * 0.45f),
                    0.80f to Color.Transparent,
                ),
                blendMode = BlendMode.Screen,
            )
            drawSoftHorizonGlow(xNorm = xNorm, intensity = a, color = bathColor)
        }
        CelestialStage.SET -> {
            drawRect(
                brush = Brush.horizontalGradient(
                    0.20f to Color.Transparent,
                    0.58f to bathColor.copy(alpha = a * 0.45f),
                    1.0f to bathColor.copy(alpha = a),
                ),
                blendMode = BlendMode.Screen,
            )
            drawSoftHorizonGlow(xNorm = xNorm, intensity = a, color = bathColor)
        }
        CelestialStage.EARLY -> drawRect(
            brush = Brush.linearGradient(
                0.0f to bathColor.copy(alpha = a),
                0.55f to bathColor.copy(alpha = a * 0.38f),
                1.0f to Color.Transparent,
                start = Offset.Zero,
                end = Offset(w * 0.85f, h * 0.95f),
            ),
            blendMode = BlendMode.Screen,
        )
        CelestialStage.LATE -> drawRect(
            brush = Brush.linearGradient(
                0.0f to Color.Transparent,
                0.45f to bathColor.copy(alpha = a * 0.38f),
                1.0f to bathColor.copy(alpha = a),
                start = Offset(w * 0.15f, h * 0.95f),
                end = Offset(w, 0f),
            ),
            blendMode = BlendMode.Screen,
        )
        CelestialStage.ZENITH -> drawRect(
            brush = Brush.verticalGradient(
                0.0f to bathColor.copy(alpha = a),
                0.52f to bathColor.copy(alpha = a * 0.30f),
                0.85f to Color.Transparent,
            ),
            blendMode = BlendMode.Screen,
        )
    }
}

private fun DrawScope.drawSoftHorizonGlow(
    xNorm: Float,
    intensity: Float,
    color: Color,
) {
    val center = Offset(xNorm * size.width, size.height * 0.46f)
    val radius = size.width * 0.28f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = intensity.coerceIn(0f, 0.20f)),
                Color.Transparent,
            ),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
        blendMode = BlendMode.Screen,
    )
}

@Composable
private fun StormLightningLayer(
    flashImageUri: String?,
    targetWidthPx: Int,
    targetHeightPx: Int,
    baseConfig: Bitmap.Config,
    allowRgb565: Boolean,
    allowHardware: Boolean,
    ultraLightActive: Boolean,
    skyMaskBitmap: ImageBitmap?,
    waterMaskBitmap: ImageBitmap?,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val flashAlpha = remember { Animatable(0f) }
    var isFlashing by remember { mutableStateOf(false) }

    LaunchedEffect(flashImageUri, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            isFlashing = false
            flashAlpha.snapTo(0f)
            while (true) {
                val intervalMs = Random.nextLong(STORM_MIN_INTERVAL_MS, STORM_MAX_INTERVAL_MS + 1L)
                delay(intervalMs)
                isFlashing = true
                try {
                    flashAlpha.animateTo(1f, animationSpec = tween(durationMillis = 55))
                    flashAlpha.animateTo(0.25f, animationSpec = tween(durationMillis = 90))
                    flashAlpha.animateTo(0.90f, animationSpec = tween(durationMillis = 65))
                    flashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 240))
                } finally {
                    isFlashing = false
                }
            }
        }
    }

    if (!isFlashing) return

    if (flashImageUri != null) {
        val flashRequest = remember(flashImageUri, baseConfig, targetWidthPx, targetHeightPx, allowHardware) {
            ImageRequest.Builder(context)
                .data(flashImageUri)
                .size(targetWidthPx, targetHeightPx)
                .bitmapConfig(baseConfig)
                .allowRgb565(allowRgb565)
                .allowHardware(allowHardware)
                .build()
        }
        AsyncImage(
            model = flashRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = flashAlpha.value },
        )
    } else {
        val mainBolt = remember { Path() }
        val branchBolt = remember { Path() }
        // Relâmpago atmosférico recortado apenas ao céu (sky_mask) + reflexo subtil na água,
        // com Brushes/Strokes/Paths cacheados por tamanho para 0 alocações por frame (PERF-05).
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = flashAlpha.value
                    if (!ultraLightActive) {
                        compositingStrategy = CompositingStrategy.Offscreen
                        blendMode = BlendMode.Screen
                    }
                }
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val strikeX = w * 0.52f
                    val glowBrush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFEAF4FF).copy(alpha = 0.72f),
                            Color(0xFFA8C9FF).copy(alpha = 0.30f),
                            Color.Transparent,
                        ),
                        center = Offset(strikeX, h * 0.24f),
                        radius = size.maxDimension * 0.45f,
                    )
                    mainBolt.reset()
                    mainBolt.moveTo(strikeX - w * 0.02f, 0f)
                    mainBolt.lineTo(strikeX - w * 0.005f, h * 0.14f)
                    mainBolt.lineTo(strikeX + w * 0.018f, h * 0.24f)
                    mainBolt.lineTo(strikeX - w * 0.012f, h * 0.36f)
                    mainBolt.lineTo(strikeX + w * 0.010f, h * 0.48f)
                    mainBolt.lineTo(strikeX - w * 0.004f, h * 0.65f)

                    branchBolt.reset()
                    branchBolt.moveTo(strikeX + w * 0.018f, h * 0.24f)
                    branchBolt.lineTo(strikeX + w * 0.055f, h * 0.34f)
                    branchBolt.lineTo(strikeX + w * 0.070f, h * 0.44f)

                    val haloStroke = Stroke(width = w * 0.009f, cap = StrokeCap.Round)
                    val coreStroke = Stroke(width = w * 0.003f, cap = StrokeCap.Round)
                    val branchStroke = Stroke(width = w * 0.002f, cap = StrokeCap.Round)
                    val haloColor = Color(0xFFB8DCFF).copy(alpha = 0.55f)
                    val branchColor = Color(0xFFDCEEFF).copy(alpha = 0.75f)
                    val dstSize = IntSize(w.roundToInt(), h.roundToInt())

                    onDrawBehind {
                        drawRect(brush = glowBrush)
                        drawPath(path = mainBolt, color = haloColor, style = haloStroke)
                        drawPath(path = mainBolt, color = Color.White, style = coreStroke)
                        drawPath(path = branchBolt, color = branchColor, style = branchStroke)
                        if (!ultraLightActive && skyMaskBitmap != null) {
                            drawImage(
                                image = skyMaskBitmap,
                                dstSize = dstSize,
                                blendMode = BlendMode.DstIn,
                                filterQuality = resolveWallpaperFilterQuality(ultraLightActive),
                            )
                        }
                    }
                },
        )

        if (!ultraLightActive && waterMaskBitmap != null) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = flashAlpha.value * 0.45f
                        compositingStrategy = CompositingStrategy.Offscreen
                        blendMode = BlendMode.Screen
                    }
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val center = Offset(w * 0.52f, h * 0.72f)
                        val radius = w * 0.16f
                        val waterBrush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFDDEEFF).copy(alpha = 0.70f),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = radius,
                        )
                        val dstSize = IntSize(w.roundToInt(), h.roundToInt())
                        onDrawBehind {
                            drawCircle(
                                brush = waterBrush,
                                radius = radius,
                                center = center,
                            )
                            drawImage(
                                image = waterMaskBitmap,
                                dstSize = dstSize,
                                blendMode = BlendMode.DstIn,
                                filterQuality = resolveWallpaperFilterQuality(ultraLightActive),
                            )
                        }
                    },
            )
        }
    }
}

internal fun resolveMaskSampleSize(useLowGpuFootprint: Boolean): Int =
    if (useLowGpuFootprint) 4 else 1

internal fun resolveWallpaperFilterQuality(ultraLightActive: Boolean): FilterQuality =
    if (ultraLightActive) FilterQuality.Low else FilterQuality.High

@Composable
private fun rememberMaskImageBitmap(
    uri: String?,
    reduceSampleSize: Boolean,
): ImageBitmap? {
    val context = LocalContext.current
    var imageBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            // Liberta apenas a referência sem recycle() agressivo para evitar
            // "Canvas: trying to use a recycled bitmap" no RenderThread.
            imageBitmap = null
        }
    }
    LaunchedEffect(uri, reduceSampleSize) {
        val next = withContext(Dispatchers.IO) {
            loadMaskBitmap(
                context = context,
                uri = uri,
                sampleSize = resolveMaskSampleSize(reduceSampleSize),
            )
        }
        imageBitmap = next
    }
    return imageBitmap
}

private fun loadMaskBitmap(
    context: Context,
    uri: String?,
    sampleSize: Int,
): ImageBitmap? {
    if (uri.isNullOrBlank()) return null
    return runCatching {
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val stream = when {
            uri.startsWith(ANDROID_ASSET_PREFIX) -> {
                context.assets.open(uri.removePrefix(ANDROID_ASSET_PREFIX))
            }
            uri.startsWith("file://") -> {
                Uri.parse(uri).path?.let { File(it).inputStream() }
            }
            else -> null
        } ?: return null

        stream.use { input ->
            BitmapFactory.decodeStream(input, null, opts)?.asImageBitmap()
        }
    }.getOrNull()
}

private class MoonLitPathCache {
    var cx: Float = Float.NaN
    var cy: Float = Float.NaN
    var r: Float = Float.NaN
    var phaseAngleRad: Double = Double.NaN
    val path: Path = Path()
}

private fun DrawScope.drawRealisticProceduralMoon(
    xNorm: Float,
    yNorm: Float,
    rotationDeg: Float,
    alpha: Float,
    phaseIndex: Int,
    illumination: Float,
    pathCache: MoonLitPathCache,
) {
    val clampedPhase = phaseIndex.coerceIn(0, 7)
    if (clampedPhase == 0 || alpha <= 0.005f) return

    val clampedIllum = illumination.coerceIn(0f, 1f)
    val center = Offset(xNorm * size.width, yNorm * size.height)
    val radius = (size.minDimension * 0.036f).coerceIn(20f, 52f)

    // Halo curto e de queda exponencial rápida: mantém céu e estrelas nítidos junto ao disco
    val glowRadius = radius * 1.85f
    val glowColor = Color(0xFFC8DCF2)
    val glowPeak = (0.13f * alpha * (0.28f + 0.72f * clampedIllum)).coerceIn(0f, 0.13f)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to glowColor.copy(alpha = glowPeak),
                0.50f to glowColor.copy(alpha = glowPeak * 0.68f),
                0.62f to glowColor.copy(alpha = glowPeak * 0.28f),
                0.75f to glowColor.copy(alpha = glowPeak * 0.07f),
                0.89f to glowColor.copy(alpha = glowPeak * 0.015f),
                1.00f to Color.Transparent,
            ),
            center = center,
            radius = glowRadius,
        ),
        radius = glowRadius,
        center = center,
    )

    withTransform({
        rotate(degrees = rotationDeg, pivot = center)
    }) {
        val phaseAngle = (clampedPhase / 8.0) * 2.0 * PI
        val litPath = buildMoonLitPath(
            cx = center.x,
            cy = center.y,
            r = radius,
            phaseAngleRad = phaseAngle,
            cache = pathCache,
        )

        // Em Lua Cheia suaviza ligeiramente o pico de luminância para evitar blooming em TV;
        // em crescente/minguante preserva contraste mais claro para manter legibilidade.
        val coreColor = lerp(Color(0xFFEDF2F8), Color(0xFFDEE5EF), clampedIllum)
        val midColor = lerp(Color(0xFFD2DBE8), Color(0xFFC3CDD9), clampedIllum)
        val edgeColor = lerp(Color(0xFFB3C0D3), Color(0xFFA2B0C4), clampedIllum)

        clipPath(litPath) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to coreColor.copy(alpha = alpha),
                        0.60f to midColor.copy(alpha = alpha),
                        1.00f to edgeColor.copy(alpha = alpha * 0.94f),
                    ),
                    center = Offset(center.x - radius * 0.18f, center.y - radius * 0.22f),
                    radius = radius * 1.25f,
                ),
                radius = radius,
                center = center,
            )
            // Mares lunares subtis para profundidade sem parecer um foco branco chapado
            drawCircle(
                color = Color(0xFF738499).copy(alpha = 0.26f * alpha),
                radius = radius * 0.34f,
                center = Offset(center.x + radius * 0.20f, center.y - radius * 0.18f),
            )
            drawCircle(
                color = Color(0xFF738499).copy(alpha = 0.21f * alpha),
                radius = radius * 0.26f,
                center = Offset(center.x - radius * 0.22f, center.y + radius * 0.20f),
            )
            drawCircle(
                color = Color(0xFF6D7E93).copy(alpha = 0.14f * alpha),
                radius = radius * 0.19f,
                center = Offset(center.x + radius * 0.06f, center.y + radius * 0.26f),
            )
        }
    }
}

private fun buildMoonLitPath(
    cx: Float,
    cy: Float,
    r: Float,
    phaseAngleRad: Double,
    cache: MoonLitPathCache,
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

private fun DrawScope.drawWaterShimmerReflection(
    centerX: Float,
    topY: Float,
    bottomY: Float,
    baseColor: Color,
    alpha: Float,
    widthScale: Float = 1f,
    isLunar: Boolean = false,
) {
    val bandHeight = (bottomY - topY).coerceAtLeast(1f)
    val effectiveWidthScale = if (isLunar) widthScale * 0.62f else widthScale
    val baseRadius = size.width * 0.065f * effectiveWidthScale
    val clampedAlpha = (if (isLunar) alpha * 0.62f else alpha).coerceIn(0f, 1f)
    val columnPeakFactor = if (isLunar) 0.34f else 0.52f
    val columnMidStop = if (isLunar) 0.38f else 0.45f
    val columnMidFactor = if (isLunar) 0.12f else 0.22f
    val streakCenterColor = if (isLunar) Color(0xFFD5E4F5) else Color.White
    val streakCenterFactor = if (isLunar) 0.72f else 0.85f
    val streakSideFactor = if (isLunar) 0.42f else 0.55f
    val baseHalfWidthStart = if (isLunar) 0.012f else 0.018f
    val baseHalfWidthStep = if (isLunar) 0.036f else 0.052f

    // 1. Coluna difusa suave sobre a baía (mais estreita e contida no luar noturno)
    withTransform({
        translate(left = centerX, top = topY + bandHeight * 0.48f)
        scale(
            scaleX = 1.0f,
            scaleY = (bandHeight * 0.50f) / baseRadius.coerceAtLeast(1f),
            pivot = Offset.Zero,
        )
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to baseColor.copy(alpha = clampedAlpha * columnPeakFactor),
                    columnMidStop to baseColor.copy(alpha = clampedAlpha * columnMidFactor),
                    1.0f to Color.Transparent,
                ),
                center = Offset.Zero,
                radius = baseRadius,
            ),
            radius = baseRadius,
            center = Offset.Zero,
        )
    }

    // 2. Faixas horizontais cintilantes quebradas pelas ondas (mais estreitas no horizonte, mais largas junto à praia)
    val streakCount = 14
    for (i in 0 until streakCount) {
        val t = (i + 0.5f) / streakCount
        val y = topY + t * t * bandHeight * 0.92f
        val halfWidth = size.width * (baseHalfWidthStart + baseHalfWidthStep * t) * effectiveWidthScale
        val jitter = ((i % 3) - 1) * size.width * 0.0045f * t
        val streakAlpha = clampedAlpha * (0.68f - 0.34f * t) * (if (i % 2 == 0) 1.0f else 0.72f)
        val strokeW = (bandHeight * (0.010f + 0.014f * t)).coerceAtLeast(1.4f)
        val p1 = Offset(centerX + jitter - halfWidth, y)
        val p2 = Offset(centerX + jitter + halfWidth, y)
        drawLine(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.32f to baseColor.copy(alpha = streakAlpha * streakSideFactor),
                    0.50f to streakCenterColor.copy(alpha = streakAlpha * streakCenterFactor),
                    0.68f to baseColor.copy(alpha = streakAlpha * streakSideFactor),
                    1.0f to Color.Transparent,
                ),
                start = p1,
                end = p2,
            ),
            start = p1,
            end = p2,
            strokeWidth = strokeW,
            cap = StrokeCap.Round,
        )
    }
}

private const val ANDROID_ASSET_PREFIX = "file:///android_asset/"
private const val BASE_CROSSFADE_MS = 1_500
private const val STORM_MIN_INTERVAL_MS = 20_000L
private const val STORM_MAX_INTERVAL_MS = 40_000L
