package io.pureg.launcher.feature.wallpaper.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition
import io.pureg.launcher.ui.glass.rememberAntiBandingNoiseBrush
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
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
    showReadabilityScrim: Boolean = true,
    skyOnlyFraming: Boolean = false,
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

    val skyFramingProgress by animateFloatAsState(
        targetValue = if (skyOnlyFraming) 1f else 0f,
        animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing),
        label = "wallpaper_sky_framing",
    )

    val targetWidthPx = if (useLowGpuFootprint) 1280 else profile.maxWallpaperWidthPx.coerceAtMost(1920)
    val targetHeightPx = if (useLowGpuFootprint) 720 else profile.maxWallpaperHeightPx.coerceAtMost(1080)
    val isSkyMaskReady = scene.skyMaskUri == null || skyMaskBitmap != null
    // Cor dos scrims sensível ao tema (aplicada apenas na camada leve de scrim de transição;
    // nunca invalida o bitmap pré-composto, eliminando frames Davey na troca de tema — A3).
    val readabilityScrimColor = PureGTokens.ReadabilityScrim
    val isGlassDay = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
        PureGTokens.activeGlassDayPeriod == DayPeriod.DAY

    val recycleScope = rememberCoroutineScope()
    var bakedWallpaper by remember { mutableStateOf<BakedWallpaperHolder?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            val toRelease = bakedWallpaper
            bakedWallpaper = null
            if (toRelease != null) {
                scheduleSafeBitmapRecycle(toRelease.androidBitmap)
            }
        }
    }

    LaunchedEffect(
        scene.primaryImageUri,
        scene.foregroundMaskUri,
        scene.moonSpriteUri,
        scene.celestial,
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureGColors.Background)
            .graphicsLayer {
                if (skyFramingProgress > 0.001f) {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    val s = 1f + 0.92f * skyFramingProgress
                    scaleX = s
                    scaleY = s
                }
            },
    ) {
        val activeHolder = bakedWallpaper
        if (activeHolder != null && !activeHolder.androidBitmap.isRecycled) {
            Image(
                bitmap = activeHolder.imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Scrim de transição desenhado fora do bake: animar `extraScrimAlpha` já não
        // invalida o bitmap pré-composto (evita dezenas de recomposições do wallpaper).
        val effectiveExtraScrim = remember(extraScrimAlpha, readabilityScrimColor, isGlassDay, showReadabilityScrim) {
            if (!showReadabilityScrim) {
                0f
            } else {
                val raw = extraScrimAlpha.coerceIn(0f, 0.85f)
                val isLightScrim = readabilityScrimColor.red > 0.5f &&
                    readabilityScrimColor.green > 0.5f &&
                    readabilityScrimColor.blue > 0.5f
                when {
                    // Glass em Dia: véu suficiente para texto branco ≥4.5:1 sobre céus
                    // claros (antes teto 12% lavava a paisagem e o texto). Sem forçar
                    // preto-e-branco: o véu é escuro translúcido sobre a foto viva.
                    isGlassDay -> (raw * 0.55f).coerceIn(0f, 0.36f)
                    isLightScrim -> (raw * 0.30f).coerceIn(0f, 0.16f)
                    else -> raw
                }
            }
        }
        if (effectiveExtraScrim > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(readabilityScrimColor.copy(alpha = effectiveExtraScrim)),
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

private fun scheduleSafeBitmapRecycle(bitmap: Bitmap) {
    if (bitmap.isRecycled) return
    val handler = android.os.Handler(android.os.Looper.getMainLooper())
    handler.postDelayed(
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
            drawRect(color = PureGColors.Background)
            val baseBmp = baseAndroid
            if (baseBmp != null) {
                drawCenterCroppedImage(baseBmp.asImageBitmap(), w, h)
                // Recicla a imagem base imediatamente após a cópia para outAndroid,
                // evitando empilhar 3 bitmaps full-screen simultâneos em RAM ([CRIT-06]).
                baseBmp.recycle()
                baseAndroid = null
            }

            // Grupo Sol + Lua (composto 1 única vez fora do loop de frames)
            if (hasSun || hasMoon) {
                // Sob memória conservadora/ultra-leve usa a config do perfil (RGB_565):
                // o disco solar/lua é suave e não precisa de alfa de 8 bits por canal.
                val celConfig = if (ultraLightActive || useLowGpuFootprint) outputConfig else Bitmap.Config.ARGB_8888
                val celBmp = Bitmap.createBitmap(w, h, celConfig).also {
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

            // Reflexo cintilante na água
            if (!ultraLightActive && scene.showWaterReflection && scene.reflectionAlpha > 0.01f) {
                if (useLowGpuFootprint || waterMaskBitmap == null) {
                    drawWaterShimmerReflection(
                        centerX = (scene.reflectionX * w).coerceIn(w * 0.28f, w * 0.56f),
                        topY = h * 0.445f,
                        bottomY = h * 0.675f,
                        baseColor = Color(scene.reflectionColorArgb),
                        alpha = scene.reflectionAlpha * (if (useLowGpuFootprint) 0.72f else 1f),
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
                            centerX = (scene.reflectionX * w).coerceIn(w * 0.28f, w * 0.56f),
                            topY = h * 0.445f,
                            bottomY = h * 0.690f,
                            baseColor = Color(scene.reflectionColorArgb),
                            alpha = scene.reflectionAlpha,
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            targetBitmap.prepareToDraw()
        }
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

private fun DrawScope.drawSunAtmosphereAndDisk(
    sunX: Float,
    sunY: Float,
    sunAlpha: Float,
    sunColorArgb: Long,
) {
    val center = Offset(sunX * size.width, sunY * size.height)
    val sunColor = Color(sunColorArgb)
    val minDim = size.minDimension

    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to sunColor.copy(alpha = (0.22f * sunAlpha).coerceIn(0f, 1f)),
                0.35f to sunColor.copy(alpha = (0.09f * sunAlpha).coerceIn(0f, 1f)),
                1.0f to Color.Transparent,
            ),
            center = center,
            radius = minDim * 0.42f,
        ),
        radius = minDim * 0.42f,
        center = center,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = (0.55f * sunAlpha).coerceIn(0f, 1f)),
                0.30f to sunColor.copy(alpha = (0.28f * sunAlpha).coerceIn(0f, 1f)),
                0.70f to sunColor.copy(alpha = (0.06f * sunAlpha).coerceIn(0f, 1f)),
                1.0f to Color.Transparent,
            ),
            center = center,
            radius = minDim * 0.14f,
        ),
        radius = minDim * 0.14f,
        center = center,
    )
    val rayLen = minDim * 0.13f
    val rayAlpha = (0.14f * sunAlpha).coerceIn(0f, 1f)
    for (k in 0 until 3) {
        val angleRad = Math.toRadians(15.0 + k * 60.0)
        val dx = (cos(angleRad) * rayLen).toFloat()
        val dy = (sin(angleRad) * rayLen).toFloat()
        val p1 = Offset(center.x - dx, center.y - dy)
        val p2 = Offset(center.x + dx, center.y + dy)
        drawLine(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.44f to sunColor.copy(alpha = rayAlpha * 0.55f),
                    0.50f to Color.White.copy(alpha = rayAlpha),
                    0.56f to sunColor.copy(alpha = rayAlpha * 0.55f),
                    1.0f to Color.Transparent,
                ),
                start = p1,
                end = p2,
            ),
            start = p1,
            end = p2,
            strokeWidth = (minDim * 0.0045f).coerceAtLeast(1.5f),
            cap = StrokeCap.Round,
        )
    }
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.White.copy(alpha = (1.0f * sunAlpha).coerceIn(0f, 1f)),
                0.55f to Color.White.copy(alpha = (0.88f * sunAlpha).coerceIn(0f, 1f)),
                0.82f to sunColor.copy(alpha = (0.45f * sunAlpha).coerceIn(0f, 1f)),
                1.0f to Color.Transparent,
            ),
            center = center,
            radius = minDim * 0.024f,
        ),
        radius = minDim * 0.024f,
        center = center,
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

@Composable
private fun StormLightningLayer(
    flashImageUri: String?,
    targetWidthPx: Int,
    targetHeightPx: Int,
    baseConfig: Bitmap.Config,
    allowRgb565: Boolean,
    allowHardware: Boolean,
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
        // Relâmpago atmosférico recortado apenas ao céu (sky_mask) + reflexo subtil na água
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = flashAlpha.value
                    compositingStrategy = CompositingStrategy.Offscreen
                    blendMode = BlendMode.Screen
                },
        ) {
            val w = size.width
            val h = size.height
            val strikeX = w * 0.52f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFEAF4FF).copy(alpha = 0.72f),
                        Color(0xFFA8C9FF).copy(alpha = 0.30f),
                        Color.Transparent,
                    ),
                    center = Offset(strikeX, h * 0.24f),
                    radius = size.maxDimension * 0.45f,
                ),
            )

            // Descarga principal no vão central atrás das colinas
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
            drawPath(
                path = mainBolt,
                color = Color(0xFFB8DCFF).copy(alpha = 0.55f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.009f, cap = StrokeCap.Round),
            )
            drawPath(
                path = mainBolt,
                color = Color.White,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.003f, cap = StrokeCap.Round),
            )
            drawPath(
                path = branchBolt,
                color = Color(0xFFDCEEFF).copy(alpha = 0.75f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.002f, cap = StrokeCap.Round),
            )

            if (skyMaskBitmap != null) {
                drawImage(
                    image = skyMaskBitmap,
                    dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                    blendMode = BlendMode.DstIn,
                )
            }
        }

        if (waterMaskBitmap != null) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = flashAlpha.value * 0.45f
                        compositingStrategy = CompositingStrategy.Offscreen
                        blendMode = BlendMode.Screen
                    },
            ) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFDDEEFF).copy(alpha = 0.70f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.52f, h * 0.72f),
                        radius = w * 0.16f,
                    ),
                    radius = w * 0.16f,
                    center = Offset(w * 0.52f, h * 0.72f),
                )
                drawImage(
                    image = waterMaskBitmap,
                    dstSize = IntSize(w.roundToInt(), h.roundToInt()),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
    }
}

@Composable
private fun rememberMaskImageBitmap(
    uri: String?,
    reduceSampleSize: Boolean,
): ImageBitmap? {
    val context = LocalContext.current
    var imageBitmap by remember(uri, reduceSampleSize) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(uri, reduceSampleSize) {
        val previous = imageBitmap
        val next = withContext(Dispatchers.IO) {
            loadMaskBitmap(context, uri, sampleSize = if (reduceSampleSize) 4 else 2)
        }
        imageBitmap = next
        // Liberta a máscara anterior só depois de a nova estar pronta (nunca a que está em uso).
        if (previous !== next) {
            runCatching { previous?.asAndroidBitmap()?.recycle() }
        }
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
) {
    val bandHeight = (bottomY - topY).coerceAtLeast(1f)
    val baseRadius = size.width * 0.065f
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
        val halfWidth = size.width * (0.018f + 0.052f * t)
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
