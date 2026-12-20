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
import androidx.compose.ui.graphics.CompositingStrategy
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
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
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
    val skyMaskBitmap = rememberMaskImageBitmap(scene.skyMaskUri, reduceSampleSize = true)
    val waterMaskBitmap = if (!useLowGpuFootprint || scene.isStormActive) {
        rememberMaskImageBitmap(scene.waterMaskUri, reduceSampleSize = true)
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
        scene.moonSpriteUri,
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
        scene.condition,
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
                modifier = Modifier.fillMaxSize(),
            )
        }
        val activeHolder = bakedWallpaper
        if (activeHolder != null && !activeHolder.androidBitmap.isRecycled) {
            Image(
                bitmap = activeHolder.imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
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

        // Camada de efeitos festivos do Modo Natal, por cima da paisagem real da estação
        // (grinalda/bokeh quente nas margens superiores + neve/brilho festivo a cair devagar)
        if (scene.isChristmasActive) {
            ChristmasFestiveLayer(ultraLightActive = profile.ultraLightActive)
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
    var moonSpriteAndroid: Bitmap? = null
    var foregroundMaskAndroid: Bitmap? = null
    var atmoAndroid: Bitmap? = null
    var waterAndroid: Bitmap? = null
    var succeeded = false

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
        val hasMoon = moon.isVisible && moon.alpha > 0.005f && moon.phaseIndex > 0

        drawScope.draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = ComposeCanvas(outImage),
            size = sizeF,
        ) {
            drawRect(color = Color(0xFF090C11))
            val baseBmp = baseAndroid
            if (baseBmp != null) {
                drawCenterCroppedImage(baseBmp.asImageBitmap(), w, h)
                // Recicla a imagem base imediatamente após a cópia para outAndroid,
                // evitando empilhar 3 bitmaps full-screen simultâneos em RAM ([CRIT-06]).
                baseBmp.recycle()
                baseAndroid = null
            }

            // Banho de luz direcional alinhado ao patamar ativo: feixe quente à esquerda no
            // nascer, iluminação superior suave ao meio-dia, banho dourado à direita ao pôr do
            // sol; a intensidade já inclui a atenuação meteorológica (desaparece suavemente
            // sob chuva forte/tempestade/neve/nevoeiro denso).
            if (hasSun) {
                drawStageLightBath(
                    stage = sun.stage,
                    xNorm = sun.x,
                    intensity = sun.alpha,
                )
            } else if (hasMoon) {
                drawStageMoonLightBath(
                    stage = moon.stage,
                    intensity = moon.alpha,
                    illumination = moon.illuminationFraction,
                )
            }

            // Grupo Sol + Lua (composto 1 única vez fora do loop de frames)
            if (hasSun || hasMoon) {
                // O bitmap temporário celBmp TEM de ser ARGB_8888 (precisa de canal alfa
                // para transparência e BlendMode.DstIn com skyMaskBitmap; em RGB_565 ficaria
                // preto opaco e taparia toda a paisagem em boxes <= 2 GB RAM).
                // É reciclado logo abaixo após a composição.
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
                    if (hasSun) {
                        drawSunAtmosphereAndDisk(
                            sunX = sun.x,
                            sunY = sun.y,
                            sunAlpha = sun.alpha,
                            sunColorArgb = sun.colorArgb,
                        )
                    }
                    if (hasMoon) {
                        val moonSpriteUri = scene.moonSpriteUri
                        if (moonSpriteUri != null) {
                            val spriteBmp = decodeScaledBitmapFromUri(context, moonSpriteUri, 384, 384)?.also {
                                moonSpriteAndroid = it
                            }
                            if (spriteBmp != null) {
                                val moonDiameter = (w * 0.088f).coerceIn(68f, 144f)
                                val cx = moon.x * w
                                val cy = moon.y * h
                                val spriteImg = spriteBmp.asImageBitmap()
                                val scaleFit = min(
                                    moonDiameter / spriteImg.width.toFloat().coerceAtLeast(1f),
                                    moonDiameter / spriteImg.height.toFloat().coerceAtLeast(1f),
                                )
                                val drawW = (spriteImg.width * scaleFit).roundToInt().coerceAtLeast(1)
                                val drawH = (spriteImg.height * scaleFit).roundToInt().coerceAtLeast(1)
                                withTransform({
                                    rotate(degrees = moon.rotationDeg, pivot = Offset(cx, cy))
                                }) {
                                    drawImage(
                                        image = spriteImg,
                                        dstOffset = IntOffset(
                                            (cx - drawW * 0.5f).roundToInt(),
                                            (cy - drawH * 0.5f).roundToInt(),
                                        ),
                                        dstSize = IntSize(drawW, drawH),
                                        alpha = moon.alpha.coerceIn(0f, 1f),
                                    )
                                }
                            }
                        } else {
                            drawRealisticProceduralMoon(
                                xNorm = moon.x,
                                yNorm = moon.y,
                                rotationDeg = moon.rotationDeg,
                                alpha = moon.alpha,
                                phaseIndex = moon.phaseIndex,
                                illumination = moon.illuminationFraction,
                                pathCache = MoonLitPathCache(),
                            )
                        }
                    }
                    if (skyMaskBitmap != null) {
                        drawImage(
                            image = skyMaskBitmap,
                            dstSize = IntSize(w, h),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                }
                drawImage(
                    image = celImg,
                    dstSize = IntSize(w, h),
                    blendMode = if (ultraLightActive) BlendMode.SrcOver else BlendMode.Screen,
                )
                celBmp.recycle()
                celestialAndroid = null
                moonSpriteAndroid?.recycle()
                moonSpriteAndroid = null
            }

            // Máscara explícita de primeiro plano quando não existe skyMaskBitmap
            val maskUri = scene.foregroundMaskUri
            if (skyMaskBitmap == null && maskUri != null) {
                val fgBmp = decodeScaledBitmapFromUri(context, maskUri, w, h)?.also {
                    foregroundMaskAndroid = it
                }
                if (fgBmp != null) {
                    drawCenterCroppedImage(fgBmp.asImageBitmap(), w, h)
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
                            )
                        }
                        drawImage(image = atmoImg, dstSize = IntSize(w, h))
                        atmoBmp.recycle()
                        atmoAndroid = null
                    }
                }
            }

            // Reflexo especular na água alinhado ao `x` do patamar ativo: mais largo e dourado
            // no Nascer/Pôr do sol, mais focado ao Meio-dia; prateado/azulado com a Lua.
            if (!ultraLightActive && scene.showWaterReflection && scene.reflectionAlpha > 0.01f) {
                val stageWidthScale = when (scene.activeCelestialStage) {
                    CelestialStage.RISE, CelestialStage.SET -> 1.5f
                    CelestialStage.EARLY, CelestialStage.LATE -> 1.15f
                    CelestialStage.ZENITH -> 0.85f
                }
                if (useLowGpuFootprint || waterMaskBitmap == null) {
                    // Sem máscara aquática disponível, mantém o reflexo confinado à baía central
                    drawWaterShimmerReflection(
                        centerX = (scene.reflectionX * w).coerceIn(w * 0.28f, w * 0.56f),
                        topY = h * 0.445f,
                        bottomY = h * 0.675f,
                        baseColor = Color(scene.reflectionColorArgb),
                        alpha = scene.reflectionAlpha * (if (useLowGpuFootprint) 0.72f else 1f),
                        widthScale = stageWidthScale.coerceAtMost(1.15f),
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
                            baseColor = Color(scene.reflectionColorArgb),
                            alpha = scene.reflectionAlpha,
                            widthScale = stageWidthScale,
                        )
                        drawImage(
                            image = waterMaskBitmap,
                            dstSize = IntSize(w, h),
                            blendMode = BlendMode.DstIn,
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
        moonSpriteAndroid?.takeIf { !it.isRecycled }?.recycle()
        foregroundMaskAndroid?.takeIf { !it.isRecycled }?.recycle()
        atmoAndroid?.takeIf { !it.isRecycled }?.recycle()
        waterAndroid?.takeIf { !it.isRecycled }?.recycle()
    }
}

private fun DrawScope.drawCenterCroppedImage(
    src: ImageBitmap,
    dstW: Int,
    dstH: Int,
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
    )
}

private data class SunAtmosphereKey(
    val widthPx: Int,
    val heightPx: Int,
    val sunX: Float,
    val sunY: Float,
    val sunAlpha: Float,
    val sunColorArgb: Long,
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

private fun DrawScope.drawSunAtmosphereAndDisk(
    sunX: Float,
    sunY: Float,
    sunAlpha: Float,
    sunColorArgb: Long,
) {
    val key = SunAtmosphereKey(
        widthPx = size.width.roundToInt(),
        heightPx = size.height.roundToInt(),
        sunX = sunX,
        sunY = sunY,
        sunAlpha = sunAlpha,
        sunColorArgb = sunColorArgb,
    )
    val cached = cachedSunBrushes?.takeIf { it.key == key } ?: buildSunAtmosphereBrushes(key, size).also {
        cachedSunBrushes = it
    }

    drawCircle(
        brush = cached.outerBrush,
        radius = cached.outerRadius,
        center = cached.center,
    )
    drawCircle(
        brush = cached.midBrush,
        radius = cached.midRadius,
        center = cached.center,
    )
    for ((p1, p2, brush) in cached.rays) {
        drawLine(
            brush = brush,
            start = p1,
            end = p2,
            strokeWidth = cached.rayStrokeWidth,
            cap = StrokeCap.Round,
        )
    }
    drawCircle(
        brush = cached.diskBrush,
        radius = cached.diskRadius,
        center = cached.center,
    )
}

private fun buildSunAtmosphereBrushes(
    key: SunAtmosphereKey,
    size: androidx.compose.ui.geometry.Size,
): SunAtmosphereBrushes {
    val center = Offset(key.sunX * size.width, key.sunY * size.height)
    val sunColor = Color(key.sunColorArgb)
    val minDim = size.minDimension
    val sunAlpha = key.sunAlpha
    val outerRadius = minDim * 0.42f
    val outerBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to sunColor.copy(alpha = (0.22f * sunAlpha).coerceIn(0f, 1f)),
            0.35f to sunColor.copy(alpha = (0.09f * sunAlpha).coerceIn(0f, 1f)),
            1.0f to Color.Transparent,
        ),
        center = center,
        radius = outerRadius,
    )
    val midRadius = minDim * 0.14f
    val midBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color.White.copy(alpha = (0.55f * sunAlpha).coerceIn(0f, 1f)),
            0.30f to sunColor.copy(alpha = (0.28f * sunAlpha).coerceIn(0f, 1f)),
            0.70f to sunColor.copy(alpha = (0.06f * sunAlpha).coerceIn(0f, 1f)),
            1.0f to Color.Transparent,
        ),
        center = center,
        radius = midRadius,
    )
    val rayLen = minDim * 0.13f
    val rayAlpha = (0.14f * sunAlpha).coerceIn(0f, 1f)
    val rays = (0 until 3).map { k ->
        val angleRad = Math.toRadians(15.0 + k * 60.0)
        val dx = (cos(angleRad) * rayLen).toFloat()
        val dy = (sin(angleRad) * rayLen).toFloat()
        val p1 = Offset(center.x - dx, center.y - dy)
        val p2 = Offset(center.x + dx, center.y + dy)
        val rayBrush = Brush.linearGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.44f to sunColor.copy(alpha = rayAlpha * 0.55f),
                0.50f to Color.White.copy(alpha = rayAlpha),
                0.56f to sunColor.copy(alpha = rayAlpha * 0.55f),
                1.0f to Color.Transparent,
            ),
            start = p1,
            end = p2,
        )
        Triple(p1, p2, rayBrush)
    }
    val diskRadius = minDim * 0.024f
    val diskBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0.0f to Color.White.copy(alpha = (1.0f * sunAlpha).coerceIn(0f, 1f)),
            0.55f to Color.White.copy(alpha = (0.88f * sunAlpha).coerceIn(0f, 1f)),
            0.82f to sunColor.copy(alpha = (0.45f * sunAlpha).coerceIn(0f, 1f)),
            1.0f to Color.Transparent,
        ),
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
        rayStrokeWidth = (minDim * 0.0045f).coerceAtLeast(1.5f),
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
    xNorm: Float,
    intensity: Float,
) {
    val clamped = intensity.coerceIn(0f, 1f)
    if (clamped <= 0.01f) return
    val w = size.width
    val h = size.height
    val (bathColor, edgeAlpha) = when (stage) {
        CelestialStage.RISE, CelestialStage.SET -> Color(0xFFFF9E44) to 0.34f
        CelestialStage.EARLY, CelestialStage.LATE -> Color(0xFFFFC87A) to 0.24f
        CelestialStage.ZENITH -> Color(0xFFFFF6DC) to 0.16f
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
        )
        CelestialStage.LATE -> drawRect(
            brush = Brush.linearGradient(
                0.0f to Color.Transparent,
                0.45f to bathColor.copy(alpha = a * 0.38f),
                1.0f to bathColor.copy(alpha = a),
                start = Offset(w * 0.15f, h * 0.95f),
                end = Offset(w, 0f),
            ),
        )
        CelestialStage.ZENITH -> drawRect(
            brush = Brush.verticalGradient(
                0.0f to bathColor.copy(alpha = a),
                0.52f to bathColor.copy(alpha = a * 0.30f),
                0.85f to Color.Transparent,
            ),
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
    )
}

/**
 * Brilho lunar subtil e frio (prateado/azulado) sobre a paisagem, alinhado ao slot
 * do patamar noturno ativo e escalado pela fração iluminada da fase real da Lua.
 */
private fun DrawScope.drawStageMoonLightBath(
    stage: CelestialStage,
    intensity: Float,
    illumination: Float,
) {
    val clamped = intensity.coerceIn(0f, 1f)
    if (clamped <= 0.01f) return
    val a = (0.12f * clamped * (0.35f + 0.65f * illumination)).coerceIn(0f, 0.12f)
    val color = Color(0xFFDCEBFF)
    when (stage) {
        CelestialStage.RISE, CelestialStage.EARLY -> drawRect(
            brush = Brush.horizontalGradient(
                0.0f to color.copy(alpha = a),
                0.55f to Color.Transparent,
            ),
        )
        CelestialStage.LATE, CelestialStage.SET -> drawRect(
            brush = Brush.horizontalGradient(
                0.45f to Color.Transparent,
                1.0f to color.copy(alpha = a),
            ),
        )
        CelestialStage.ZENITH -> drawRect(
            brush = Brush.verticalGradient(
                0.0f to color.copy(alpha = a),
                0.60f to Color.Transparent,
            ),
        )
    }
}

private val CHRISTMAS_PALETTE = listOf(
    Color(0xFFFF3B30), // Vermelho
    Color(0xFF34C759), // Verde
    Color(0xFFFFD60A), // Dourado
    Color(0xFF0A84FF), // Azul
    Color(0xFFFF375F), // Magenta
)

/**
 * Camada natalícia desenhada por cima da paisagem real da estação/meteorologia ativa:
 * - Fio de luzes coloridas de Natal ao longo do beiral/telhado da cabana;
 * - Árvore de Natal enfeitada (camadas de pinheiro, estrela, bolas e luzes cintilantes)
 *   posicionada junto à parede direita e escadas da cabana;
 * - Reflexo colorido subtil na água.
 * Em `ultraLightActive` renderiza estaticamente em `drawWithCache`, sem animação contínua.
 */
@Composable
private fun ChristmasFestiveLayer(
    ultraLightActive: Boolean,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val phaseAnim = remember { Animatable(0.25f) }
    LaunchedEffect(ultraLightActive, lifecycleOwner) {
        if (ultraLightActive) {
            phaseAnim.snapTo(0.25f)
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                phaseAnim.snapTo(0f)
                phaseAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 12_000, easing = LinearEasing),
                )
            }
        }
    }
    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val cache = buildChristmasFestiveCache(width = size.width, height = size.height)
                onDrawBehind {
                    drawChristmasFestivity(
                        cache = cache,
                        phase = if (ultraLightActive) 0.25f else phaseAnim.value,
                        animated = !ultraLightActive,
                    )
                }
            },
    )
}

private class ChristmasFestiveCache(
    val roofCablePath: Path,
    val roofCableStroke: Stroke,
    val roofLightsX: FloatArray,
    val roofLightsY: FloatArray,
    val roofLightsColor: IntArray,
    val roofLightsPhase: FloatArray,
    val treeShadowCenter: Offset,
    val treeShadowRadiusX: Float,
    val treeShadowRadiusY: Float,
    val trunkRectLeft: Float,
    val trunkRectTop: Float,
    val trunkRectWidth: Float,
    val trunkRectHeight: Float,
    val treeTierPaths: List<Path>,
    val treeTierStroke: Stroke,
    val treeTierBrush: Brush,
    val garlandPath: Path,
    val garlandStroke: Stroke,
    val starCenter: Offset,
    val starPath: Path,
    val treeLightsX: FloatArray,
    val treeLightsY: FloatArray,
    val treeLightsColor: IntArray,
    val treeLightsPhase: FloatArray,
    val waterReflectionBrush: Brush,
    val waterReflectionTopLeft: Offset,
    val waterReflectionSize: Size,
)

private fun buildChristmasFestiveCache(width: Float, height: Float): ChristmasFestiveCache {
    fun hash01(i: Int, salt: Float): Float {
        val v = sin((i + 1) * 12.9898f + salt) * 43758.5453f
        return v - floor(v)
    }

    // 1. Luzes ao longo do telhado da cabana (beiral inclinado + beiral lateral direito)
    val leftX = width * 0.704f
    val leftY = height * 0.252f
    val peakX = width * 0.752f
    val peakY = height * 0.165f
    val midX = width * 0.783f
    val midY = height * 0.258f
    val rightX = width * 0.994f
    val rightY = height * 0.285f

    val slopeCount = 9
    val eaveCount = 16
    val totalRoofLights = slopeCount + eaveCount
    val roofX = FloatArray(totalRoofLights)
    val roofY = FloatArray(totalRoofLights)
    val roofColor = IntArray(totalRoofLights) { it % CHRISTMAS_PALETTE.size }
    val roofPhase = FloatArray(totalRoofLights) { i -> hash01(i, 1.9f) }

    val cablePath = Path().apply {
        moveTo(leftX, leftY)
        for (i in 0 until slopeCount) {
            val t = (i + 0.5f) / slopeCount
            val lx = leftX + (peakX - leftX) * t
            val ly = leftY + (peakY - leftY) * t + height * 0.004f * sin(t * PI.toFloat())
            roofX[i] = lx
            roofY[i] = ly
            lineTo(lx, ly)
        }
        lineTo(peakX, peakY)
        moveTo(midX, midY)
        for (i in 0 until eaveCount) {
            val t = (i + 0.5f) / eaveCount
            val lx = midX + (rightX - midX) * t
            val ly = midY + (rightY - midY) * t + height * 0.003f * sin(t * PI.toFloat() * 3f).let { kotlin.math.abs(it) }
            val idx = slopeCount + i
            roofX[idx] = lx
            roofY[idx] = ly
            lineTo(lx, ly)
        }
        lineTo(rightX, rightY)
    }

    // 2. Árvore de Natal junto à parede direita e escadas da cabana
    val treeCx = width * 0.916f
    val treeTopY = height * 0.222f
    val treeBaseY = height * 0.478f
    val treeHalfW = width * 0.056f
    val treeH = treeBaseY - treeTopY

    val tierSpecs = listOf(
        Triple(0.00f, 0.34f, 0.38f),
        Triple(0.20f, 0.56f, 0.62f),
        Triple(0.42f, 0.78f, 0.84f),
        Triple(0.64f, 1.00f, 1.00f),
    )
    val tierPaths = tierSpecs.map { (topFrac, botFrac, wFrac) ->
        val y0 = treeTopY + treeH * topFrac
        val y1 = treeTopY + treeH * botFrac
        val hw = treeHalfW * wFrac
        Path().apply {
            moveTo(treeCx, y0)
            lineTo(treeCx + hw, y1)
            quadraticTo(treeCx + hw * 0.45f, y1 + height * 0.012f, treeCx, y1 + height * 0.008f)
            quadraticTo(treeCx - hw * 0.45f, y1 + height * 0.012f, treeCx - hw, y1)
            close()
        }
    }

    val garlandPath = Path().apply {
        moveTo(treeCx - treeHalfW * 0.24f, treeTopY + treeH * 0.28f)
        quadraticTo(treeCx + treeHalfW * 0.10f, treeTopY + treeH * 0.36f, treeCx + treeHalfW * 0.38f, treeTopY + treeH * 0.34f)
        moveTo(treeCx - treeHalfW * 0.48f, treeTopY + treeH * 0.52f)
        quadraticTo(treeCx, treeTopY + treeH * 0.62f, treeCx + treeHalfW * 0.58f, treeTopY + treeH * 0.56f)
        moveTo(treeCx - treeHalfW * 0.74f, treeTopY + treeH * 0.76f)
        quadraticTo(treeCx, treeTopY + treeH * 0.88f, treeCx + treeHalfW * 0.82f, treeTopY + treeH * 0.80f)
    }

    val starCenter = Offset(treeCx, treeTopY - height * 0.008f)
    val starOuterR = height * 0.016f
    val starInnerR = starOuterR * 0.42f
    val starPath = Path().apply {
        for (p in 0 until 10) {
            val angle = (-PI / 2.0 + p * PI / 5.0).toFloat()
            val r = if (p % 2 == 0) starOuterR else starInnerR
            val px = starCenter.x + r * kotlin.math.cos(angle)
            val py = starCenter.y + r * sin(angle)
            if (p == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }

    val treeLightCount = 26
    val treeLX = FloatArray(treeLightCount)
    val treeLY = FloatArray(treeLightCount)
    val treeLColor = IntArray(treeLightCount) { (it * 3) % CHRISTMAS_PALETTE.size }
    val treeLPhase = FloatArray(treeLightCount) { i -> hash01(i, 4.7f) }
    for (i in 0 until treeLightCount) {
        val yFrac = 0.14f + 0.80f * ((i + 0.5f) / treeLightCount)
        val halfSpan = treeHalfW * (0.14f + 0.82f * yFrac)
        val xSpread = (hash01(i, 7.1f) * 2f - 1f) * 0.82f
        treeLX[i] = treeCx + halfSpan * xSpread
        treeLY[i] = treeTopY + treeH * yFrac
    }

    return ChristmasFestiveCache(
        roofCablePath = cablePath,
        roofCableStroke = Stroke(width = (height * 0.0020f).coerceAtLeast(1.1f)),
        roofLightsX = roofX,
        roofLightsY = roofY,
        roofLightsColor = roofColor,
        roofLightsPhase = roofPhase,
        treeShadowCenter = Offset(treeCx, treeBaseY + height * 0.010f),
        treeShadowRadiusX = treeHalfW * 1.05f,
        treeShadowRadiusY = height * 0.018f,
        trunkRectLeft = treeCx - width * 0.007f,
        trunkRectTop = treeBaseY - height * 0.006f,
        trunkRectWidth = width * 0.014f,
        trunkRectHeight = height * 0.024f,
        treeTierPaths = tierPaths,
        treeTierStroke = Stroke(width = (height * 0.0018f).coerceAtLeast(1f)),
        treeTierBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFF1E4D2B), Color(0xFF103019)),
            startY = treeTopY,
            endY = treeBaseY,
        ),
        garlandPath = garlandPath,
        garlandStroke = Stroke(width = (height * 0.0022f).coerceAtLeast(1.2f)),
        starCenter = starCenter,
        starPath = starPath,
        treeLightsX = treeLX,
        treeLightsY = treeLY,
        treeLightsColor = treeLColor,
        treeLightsPhase = treeLPhase,
        waterReflectionBrush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0x3334C759),
                Color(0x2EFF3B30),
                Color(0x260A84FF),
                Color.Transparent,
            ),
            startY = height * 0.52f,
            endY = height * 0.65f,
        ),
        waterReflectionTopLeft = Offset(width * 0.55f, height * 0.52f),
        waterReflectionSize = Size(width * 0.08f, height * 0.13f),
    )
}

private fun DrawScope.drawChristmasFestivity(
    cache: ChristmasFestiveCache,
    phase: Float,
    animated: Boolean,
) {
    val h = size.height
    val twoPi = (2.0 * PI).toFloat()

    // 1. Fio e luzes coloridas no beiral/telhado da cabana
    drawPath(
        path = cache.roofCablePath,
        color = Color(0xFF1A1F26).copy(alpha = 0.72f),
        style = cache.roofCableStroke,
    )
    val bulbR = (h * 0.0030f).coerceAtLeast(1.8f)
    for (i in cache.roofLightsX.indices) {
        val twinkle = if (animated) {
            0.28f * sin(twoPi * (phase * 2.0f + cache.roofLightsPhase[i]))
        } else {
            0f
        }
        val alpha = (0.76f + twinkle).coerceIn(0.45f, 1.0f)
        val color = CHRISTMAS_PALETTE[cache.roofLightsColor[i]]
        val center = Offset(cache.roofLightsX[i], cache.roofLightsY[i])
        drawCircle(
            color = color,
            radius = bulbR * 3.0f,
            center = center,
            alpha = (alpha * 0.30f).coerceIn(0f, 1f),
        )
        drawCircle(
            color = color,
            radius = bulbR,
            center = center,
            alpha = alpha,
        )
        drawCircle(
            color = Color.White,
            radius = bulbR * 0.38f,
            center = center,
            alpha = (alpha * 0.75f).coerceIn(0f, 1f),
        )
    }

    // 3. Árvore de Natal enfeitada junto à cabana
    drawOval(
        color = Color.Black.copy(alpha = 0.42f),
        topLeft = Offset(
            cache.treeShadowCenter.x - cache.treeShadowRadiusX,
            cache.treeShadowCenter.y - cache.treeShadowRadiusY,
        ),
        size = Size(cache.treeShadowRadiusX * 2f, cache.treeShadowRadiusY * 2f),
    )
    drawRect(
        color = Color(0xFF3A2416),
        topLeft = Offset(cache.trunkRectLeft, cache.trunkRectTop),
        size = Size(cache.trunkRectWidth, cache.trunkRectHeight),
    )
    for (tierPath in cache.treeTierPaths) {
        drawPath(path = tierPath, brush = cache.treeTierBrush)
        drawPath(
            path = tierPath,
            color = Color(0xFF2D6A3E).copy(alpha = 0.45f),
            style = cache.treeTierStroke,
        )
    }
    drawPath(
        path = cache.garlandPath,
        color = Color(0xFFFFD60A).copy(alpha = 0.55f),
        style = cache.garlandStroke,
    )

    // Estrela no topo
    drawCircle(
        color = Color(0xFFFFD60A),
        radius = h * 0.028f,
        center = cache.starCenter,
        alpha = 0.26f,
    )
    drawPath(path = cache.starPath, color = Color(0xFFFFE57F))

    // Bolas e luzes na árvore
    val treeBulbR = (h * 0.0034f).coerceAtLeast(2.0f)
    for (i in cache.treeLightsX.indices) {
        val twinkle = if (animated) {
            0.32f * sin(twoPi * (phase * 2.5f + cache.treeLightsPhase[i]))
        } else {
            0f
        }
        val alpha = (0.76f + twinkle).coerceIn(0.45f, 1.0f)
        val color = CHRISTMAS_PALETTE[cache.treeLightsColor[i]]
        val center = Offset(cache.treeLightsX[i], cache.treeLightsY[i])
        drawCircle(
            color = color,
            radius = treeBulbR * 2.8f,
            center = center,
            alpha = (alpha * 0.30f).coerceIn(0f, 1f),
        )
        drawCircle(
            color = color,
            radius = treeBulbR,
            center = center,
            alpha = alpha,
        )
        drawCircle(
            color = Color.White,
            radius = treeBulbR * 0.35f,
            center = center,
            alpha = (alpha * 0.70f).coerceIn(0f, 1f),
        )
    }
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
                            )
                        }
                    },
            )
        }
    }
}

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
            loadMaskBitmap(context, uri, sampleSize = if (reduceSampleSize) 4 else 2)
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

    val center = Offset(xNorm * size.width, yNorm * size.height)
    val radius = (size.minDimension * 0.038f).coerceIn(20f, 56f)

    val glowRadius = radius * 3.4f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFDCEBFF).copy(alpha = (0.28f * alpha * (0.25f + 0.75f * illumination)).coerceIn(0f, 1f)),
                Color.Transparent,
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

        clipPath(litPath) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFF6F8FC).copy(alpha = alpha),
                        Color(0xFFD9E1EE).copy(alpha = alpha),
                        Color(0xFFBFCADB).copy(alpha = alpha * 0.92f),
                    ),
                    center = Offset(center.x - radius * 0.18f, center.y - radius * 0.22f),
                    radius = radius * 1.25f,
                ),
                radius = radius,
                center = center,
            )
            drawCircle(
                color = Color(0xFF8C9BAE).copy(alpha = 0.18f * alpha),
                radius = radius * 0.34f,
                center = Offset(center.x + radius * 0.20f, center.y - radius * 0.18f),
            )
            drawCircle(
                color = Color(0xFF8C9BAE).copy(alpha = 0.14f * alpha),
                radius = radius * 0.26f,
                center = Offset(center.x - radius * 0.22f, center.y + radius * 0.20f),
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
) {
    val bandHeight = (bottomY - topY).coerceAtLeast(1f)
    val baseRadius = size.width * 0.065f * widthScale
    val clampedAlpha = alpha.coerceIn(0f, 1f)

    // 1. Coluna difusa suave sobre a baía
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
                    0.0f to baseColor.copy(alpha = clampedAlpha * 0.52f),
                    0.45f to baseColor.copy(alpha = clampedAlpha * 0.22f),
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
        val halfWidth = size.width * (0.018f + 0.052f * t) * widthScale
        val jitter = ((i % 3) - 1) * size.width * 0.0045f * t
        val streakAlpha = clampedAlpha * (0.68f - 0.34f * t) * (if (i % 2 == 0) 1.0f else 0.72f)
        val strokeW = (bandHeight * (0.010f + 0.014f * t)).coerceAtLeast(1.4f)
        val p1 = Offset(centerX + jitter - halfWidth, y)
        val p2 = Offset(centerX + jitter + halfWidth, y)
        drawLine(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.32f to baseColor.copy(alpha = streakAlpha * 0.55f),
                    0.50f to Color.White.copy(alpha = streakAlpha * 0.85f),
                    0.68f to baseColor.copy(alpha = streakAlpha * 0.55f),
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
