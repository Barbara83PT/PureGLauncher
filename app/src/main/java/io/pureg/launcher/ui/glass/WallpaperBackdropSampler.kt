package io.pureg.launcher.ui.glass

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.pureg.launcher.core.wallpaper.StaticWallpaperStyle
import io.pureg.launcher.core.wallpaper.WallpaperSpec
import io.pureg.launcher.feature.wallpaper.data.CustomPhotoProcessor
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.ui.WallpaperLifecycleAssetPolicy
import io.pureg.launcher.feature.wallpaper.ui.resolveContinuousSkyPalette
import io.pureg.launcher.feature.wallpaper.ui.resolveSkyPalette
import io.pureg.launcher.feature.wallpaper.ui.resolveSkyPhaseBlend
import io.pureg.launcher.feature.wallpaper.ui.resolveWeatherPhotoOverlays
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Snapshot leve pré-amostrado do fundo atual para refração Liquid Glass 2.0:
 * - [sharpBitmap]: `320×180` (~230 KB) para amostragem ótica do menisco e relógio vítreo
 * - [blurBitmap]: `160×90` (~57 KB) com desfoque separável para o interior fosco e diálogos
 * - [seedRgb]: cor tonal dominante (`0xRRGGBB`) extraída para harmonizar brilhos e véu dos modais
 */
@Immutable
class GlassBackdropSnapshot(
    val sharpBitmap: Bitmap,
    val blurBitmap: Bitmap,
    val sharpShader: BitmapShader,
    val blurShader: BitmapShader,
    val seedRgb: Int,
    val version: Int,
)

val LocalGlassBackdropSnapshot = staticCompositionLocalOf<GlassBackdropSnapshot?> { null }

/**
 * Núcleo puro de processamento de pixéis (testável na JVM) para blur separável leve
 * e extração de tonalidade dominante do wallpaper.
 */
object BackdropPixelProcessor {

    const val DEFAULT_SEED_RGB = 0x223050

    fun boxBlurRgb(
        pixels: IntArray,
        width: Int,
        height: Int,
        radius: Int,
        passes: Int = 3,
    ): IntArray {
        if (pixels.isEmpty() || width <= 0 || height <= 0 || radius <= 0 || passes <= 0) {
            return pixels.clone()
        }
        val expectedSize = width * height
        if (pixels.size < expectedSize) return pixels.clone()

        var src = pixels.copyOf(expectedSize)
        var tmp = IntArray(expectedSize)

        repeat(passes) {
            boxBlurPassHorizontal(src, tmp, width, height, radius)
            boxBlurPassVertical(tmp, src, width, height, radius)
        }
        return src
    }

    private fun boxBlurPassHorizontal(
        src: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int,
    ) {
        val window = radius * 2 + 1
        for (y in 0 until height) {
            val rowOffset = y * width
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (k in -radius..radius) {
                val sampleX = k.coerceIn(0, width - 1)
                val p = src[rowOffset + sampleX]
                sumR += (p ushr 16) and 0xFF
                sumG += (p ushr 8) and 0xFF
                sumB += p and 0xFF
            }
            for (x in 0 until width) {
                dst[rowOffset + x] = (0xFF shl 24) or
                    ((sumR / window) shl 16) or
                    ((sumG / window) shl 8) or
                    (sumB / window)

                val outX = (x - radius).coerceIn(0, width - 1)
                val inX = (x + radius + 1).coerceIn(0, width - 1)
                val pOut = src[rowOffset + outX]
                val pIn = src[rowOffset + inX]
                sumR += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                sumG += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                sumB += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }

    private fun boxBlurPassVertical(
        src: IntArray,
        dst: IntArray,
        width: Int,
        height: Int,
        radius: Int,
    ) {
        val window = radius * 2 + 1
        for (x in 0 until width) {
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (k in -radius..radius) {
                val sampleY = k.coerceIn(0, height - 1)
                val p = src[sampleY * width + x]
                sumR += (p ushr 16) and 0xFF
                sumG += (p ushr 8) and 0xFF
                sumB += p and 0xFF
            }
            for (y in 0 until height) {
                dst[y * width + x] = (0xFF shl 24) or
                    ((sumR / window) shl 16) or
                    ((sumG / window) shl 8) or
                    (sumB / window)

                val outY = (y - radius).coerceIn(0, height - 1)
                val inY = (y + radius + 1).coerceIn(0, height - 1)
                val pOut = src[outY * width + x]
                val pIn = src[inY * width + x]
                sumR += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                sumG += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                sumB += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }

    fun extractWallpaperSeedRgb(
        pixels: IntArray,
        fallbackRgb: Int = DEFAULT_SEED_RGB,
    ): Int {
        if (pixels.isEmpty()) return fallbackRgb
        var wTotal = 0.0
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0

        val step = max(1, pixels.size / 1024)
        var i = 0
        while (i < pixels.size) {
            val p = pixels[i]
            val r = ((p ushr 16) and 0xFF) / 255.0
            val g = ((p ushr 8) and 0xFF) / 255.0
            val b = (p and 0xFF) / 255.0
            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val sat = if (maxC > 0.05) (maxC - minC) / maxC else 0.0
            val weight = 0.25 + (sat * 1.45) + (maxC * 0.35)
            sumR += r * weight
            sumG += g * weight
            sumB += b * weight
            wTotal += weight
            i += step
        }

        if (wTotal <= 0.0) return fallbackRgb
        val outR = (sumR / wTotal).coerceIn(0.08, 0.92)
        val outG = (sumG / wTotal).coerceIn(0.10, 0.92)
        val outB = (sumB / wTotal).coerceIn(0.14, 0.96)
        return (((outR * 255.0).toInt() and 0xFF) shl 16) or
            (((outG * 255.0).toInt() and 0xFF) shl 8) or
            ((outB * 255.0).toInt() and 0xFF)
    }
}

private const val SHARP_W = 320
private const val SHARP_H = 180
private const val BLUR_W = 160
private const val BLUR_H = 90
private const val BLUR_RADIUS = 7

/** Passo de quantização solar (2.0°) para evitar re-amostragens e re-blurs frequentes no D-pad. */
internal const val BACKDROP_SOLAR_ELEVATION_QUANTIZATION_DEG = 2.0f

internal fun quantizeBackdropSolarElevation(solarElevationDeg: Float?): Int {
    val deg = solarElevationDeg?.takeIf { it.isFinite() } ?: return 999
    return (deg / BACKDROP_SOLAR_ELEVATION_QUANTIZATION_DEG).roundToInt()
}

/**
 * Pré-amostra uma réplica minúscula do wallpaper ativo (Modo A `.webp` real, Modo B `custom_photo.webp`
 * ou fundo estático) exclusivamente em `Dispatchers.IO`, sem `PixelCopy` e com `< 300 KB` persistentes.
 */
@Composable
fun rememberGlassBackdropSnapshot(
    enabled: Boolean,
    dynamicScene: ResolvedWallpaperScene?,
    wallpaperSpec: WallpaperSpec,
    extraScrimAlpha: Float,
    staticStyle: StaticWallpaperStyle = StaticWallpaperStyle.SYSTEM_THEME,
    dayPeriod: DayPeriod = DayPeriod.NIGHT,
    sourceMode: WallpaperSourceMode = WallpaperSourceMode.MINIMAL_SKY,
    customPhotoUpdatedAt: Long = 0L,
    customPhotoNightDimming: Boolean = true,
): GlassBackdropSnapshot? {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val fallbackBackgroundArgb = LocalPureGVisualScheme.current.surface.toArgb()
    val recycleScope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<GlassBackdropSnapshot?>(null) }
    var versionCounter by remember { mutableIntStateOf(1) }
    var isForegroundStarted by remember(lifecycleOwner) {
        mutableStateOf(WallpaperLifecycleAssetPolicy.isInitiallyActive(lifecycleOwner.lifecycle.currentState))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (WallpaperLifecycleAssetPolicy.shouldHoldAssetsForEvent(event)) {
                true -> isForegroundStarted = true
                false -> {
                    isForegroundStarted = false
                    val previous = snapshot
                    snapshot = null
                    if (previous != null) {
                        scheduleBackdropSnapshotRecycle(recycleScope, previous)
                    }
                }
                null -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            val previous = snapshot
            snapshot = null
            if (previous != null) {
                scheduleBackdropSnapshotRecycle(recycleScope, previous)
            }
        }
    }

    val quantizedElev = quantizeBackdropSolarElevation(dynamicScene?.solarElevationDeg)
    val quantizedScrim = (extraScrimAlpha * 20f).toInt()
    val effectiveEnabled = enabled && isForegroundStarted

    LaunchedEffect(
        effectiveEnabled,
        sourceMode,
        customPhotoUpdatedAt,
        customPhotoNightDimming,
        dynamicScene?.period,
        dynamicScene?.condition,
        dynamicScene?.isSolarAfternoon,
        quantizedElev,
        wallpaperSpec,
        quantizedScrim,
        staticStyle,
        dayPeriod,
    ) {
        if (!effectiveEnabled) {
            val previous = snapshot
            snapshot = null
            if (previous != null) {
                scheduleBackdropSnapshotRecycle(recycleScope, previous)
            }
            return@LaunchedEffect
        }

        if (snapshot == null) {
            delay(350L)
        }

        val built = withContext(Dispatchers.IO) {
            buildBackdropSnapshot(
                context = context,
                dynamicScene = dynamicScene,
                sourceMode = sourceMode,
                customPhotoNightDimming = customPhotoNightDimming,
                wallpaperSpec = wallpaperSpec,
                staticStyle = staticStyle,
                dayPeriod = dayPeriod,
                extraScrimAlpha = extraScrimAlpha,
                fallbackBackgroundArgb = fallbackBackgroundArgb,
                version = versionCounter,
            )
        }
        if (built != null) {
            val previous = snapshot
            versionCounter += 1
            snapshot = built
            if (previous != null && previous !== built) {
                scheduleBackdropSnapshotRecycle(recycleScope, previous)
            }
        }
    }

    return snapshot
}

internal fun shouldEnableBackdropSampler(
    ultraLightActive: Boolean,
    isModalActive: Boolean,
    menuThemeMode: MenuThemeMode,
    enableLiquidClock: Boolean,
): Boolean = !ultraLightActive && (
    isModalActive || (menuThemeMode == MenuThemeMode.LIQUID_GLASS && enableLiquidClock)
)

internal fun scheduleBackdropSnapshotRecycle(
    scope: CoroutineScope,
    previous: GlassBackdropSnapshot,
) {
    scope.launch(NonCancellable) {
        runCatching { withFrameNanos { } }
        runCatching { withFrameNanos { } }
        delay(120L)
        recycleBackdropSnapshotNow(previous)
    }
}

internal fun recycleBackdropSnapshotNow(snapshot: GlassBackdropSnapshot) {
    runCatching {
        if (!snapshot.sharpBitmap.isRecycled) {
            snapshot.sharpBitmap.recycle()
        }
    }
    runCatching {
        if (!snapshot.blurBitmap.isRecycled) {
            snapshot.blurBitmap.recycle()
        }
    }
}

private fun buildBackdropSnapshot(
    context: Context,
    dynamicScene: ResolvedWallpaperScene?,
    sourceMode: WallpaperSourceMode,
    customPhotoNightDimming: Boolean,
    wallpaperSpec: WallpaperSpec,
    staticStyle: StaticWallpaperStyle,
    dayPeriod: DayPeriod,
    extraScrimAlpha: Float,
    fallbackBackgroundArgb: Int,
    version: Int,
): GlassBackdropSnapshot? = runCatching {
    val sharp = Bitmap.createBitmap(SHARP_W, SHARP_H, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(sharp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)

    if (dynamicScene != null) {
        var drawnCustomPhoto = false
        if (sourceMode == WallpaperSourceMode.CUSTOM_PHOTO) {
            drawnCustomPhoto = drawCustomPhotoToSampleCanvas(
                context = context,
                canvas = canvas,
                paint = paint,
                applyNightDimming = customPhotoNightDimming && dynamicScene.period == DayPeriod.NIGHT,
            )
        }
        if (!drawnCustomPhoto) {
            drawMinimalSkyRealAssetsToSampleCanvas(
                context = context,
                scene = dynamicScene,
                canvas = canvas,
                paint = paint,
            )
        }
    } else {
        when (wallpaperSpec) {
            is WallpaperSpec.StaticGradient -> {
                val sampleOptions = BitmapFactory.Options().apply {
                    inSampleSize = 4
                    inScaled = false
                }
                val staticBitmap = BitmapFactory.decodeResource(
                    context.resources,
                    staticStyle.backgroundRes(dayPeriod == DayPeriod.DAY),
                    sampleOptions,
                )
                if (staticBitmap != null) {
                    drawBitmapCenterCrop(staticBitmap, canvas, SHARP_W, SHARP_H, paint)
                    staticBitmap.recycle()
                } else {
                    canvas.drawColor(wallpaperSpec.middleColorArgb.toInt())
                    val radialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            SHARP_W * 0.5f,
                            0f,
                            SHARP_W * 0.85f,
                            intArrayOf(
                                Color(wallpaperSpec.accentGlowArgb).copy(alpha = 0.42f).toArgb(),
                                android.graphics.Color.TRANSPARENT,
                            ),
                            floatArrayOf(0f, 1f),
                            Shader.TileMode.CLAMP,
                        )
                    }
                    canvas.drawRect(0f, 0f, SHARP_W.toFloat(), SHARP_H.toFloat(), radialPaint)
                }
            }

            is WallpaperSpec.StaticDrawable -> {
                canvas.drawColor(wallpaperSpec.fallbackColorArgb.toInt())
                val bmp = BitmapFactory.decodeResource(context.resources, wallpaperSpec.drawableResId)
                if (bmp != null) {
                    drawBitmapCenterCrop(bmp, canvas, SHARP_W, SHARP_H, paint)
                    bmp.recycle()
                }
            }

            is WallpaperSpec.DynamicUri -> {
                drawUriToCanvas(
                    context = context,
                    uri = wallpaperSpec.uri,
                    canvas = canvas,
                    targetW = SHARP_W,
                    targetH = SHARP_H,
                    fallbackColor = wallpaperSpec.fallbackColorArgb.toInt(),
                    paint = paint,
                )
            }
        }
    }

    if (extraScrimAlpha > 0.01f) {
        val scrimPaint = Paint().apply {
            color = android.graphics.Color.BLACK
            alpha = (extraScrimAlpha.coerceIn(0f, 0.85f) * 255f).toInt()
        }
        canvas.drawRect(0f, 0f, SHARP_W.toFloat(), SHARP_H.toFloat(), scrimPaint)
    } else if (dynamicScene != null) {
        val topScrim = Paint().apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                SHARP_H * 0.38f,
                intArrayOf(0x61000000, android.graphics.Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, SHARP_W.toFloat(), SHARP_H * 0.38f, topScrim)
    }

    val smallSharp = Bitmap.createScaledBitmap(sharp, BLUR_W, BLUR_H, true)
    val srcPixels = IntArray(BLUR_W * BLUR_H)
    smallSharp.getPixels(srcPixels, 0, BLUR_W, 0, 0, BLUR_W, BLUR_H)
    if (smallSharp !== sharp) {
        smallSharp.recycle()
    }

    val seedRgb = BackdropPixelProcessor.extractWallpaperSeedRgb(srcPixels)
    val blurredPixels = BackdropPixelProcessor.boxBlurRgb(
        pixels = srcPixels,
        width = BLUR_W,
        height = BLUR_H,
        radius = BLUR_RADIUS,
        passes = 3,
    )
    val blur = Bitmap.createBitmap(blurredPixels, BLUR_W, BLUR_H, Bitmap.Config.ARGB_8888)

    sharp.prepareToDraw()
    blur.prepareToDraw()

    val sharpShader = BitmapShader(sharp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
        }
    }
    val blurShader = BitmapShader(blur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
        }
    }

    GlassBackdropSnapshot(
        sharpBitmap = sharp,
        blurBitmap = blur,
        sharpShader = sharpShader,
        blurShader = blurShader,
        seedRgb = seedRgb,
        version = version,
    )
}.getOrNull()

/**
 * Amostra diretamente `custom_photo.webp` em downscale leve (`inSampleSize` para ~320×180),
 * libertando o bitmap temporário de imediato.
 */
private fun drawCustomPhotoToSampleCanvas(
    context: Context,
    canvas: Canvas,
    paint: Paint,
    applyNightDimming: Boolean,
): Boolean {
    val file = CustomPhotoProcessor.customPhotoFile(context)
    if (!CustomPhotoProcessor.isCustomPhotoFileValid(file)) return false
    val decoded = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        while ((bounds.outWidth / (sample * 2)) >= SHARP_W && (bounds.outHeight / (sample * 2)) >= SHARP_H) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    }.getOrNull() ?: return false

    drawBitmapCenterCrop(decoded, canvas, SHARP_W, SHARP_H, paint)
    decoded.recycle()

    if (applyNightDimming) {
        canvas.drawColor(0x330A1529)
    }
    return true
}

/**
 * Amostra a fase real do céu `.webp` (10 fases em `assets/minimal_sky/`) com downscale 4x
 * (`480×270`) e aplica o crossfade + tonalidade meteorológica, recorrendo ao gradiente apenas se
 * o asset falhar.
 */
private fun drawMinimalSkyRealAssetsToSampleCanvas(
    context: Context,
    scene: ResolvedWallpaperScene,
    canvas: Canvas,
    paint: Paint,
) {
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
    val primaryBmp = decodeAssetDownscaled(context, blend.primary.assetPath)
    if (primaryBmp != null) {
        paint.alpha = 255
        drawBitmapCenterCrop(primaryBmp, canvas, SHARP_W, SHARP_H, paint)
        primaryBmp.recycle()

        if (blend.secondary != blend.primary && blend.blendFactor > 0.04f) {
            val secondaryBmp = decodeAssetDownscaled(context, blend.secondary.assetPath)
            if (secondaryBmp != null) {
                paint.alpha = (blend.blendFactor.coerceIn(0f, 1f) * 255f).roundToInt()
                drawBitmapCenterCrop(secondaryBmp, canvas, SHARP_W, SHARP_H, paint)
                paint.alpha = 255
                secondaryBmp.recycle()
            }
        }
        val overlaySpec = resolveWeatherPhotoOverlays(
            condition = scene.condition,
            cloudCoverPercent = scene.cloudCoverPercent,
            solarElevationDeg = elev,
            moonIllumination = scene.moonIlluminationFraction,
            isAnimated = false,
        )
        if (overlaySpec.weatherTintAlpha > 0.01f) {
            canvas.drawColor(overlaySpec.weatherTintColor.copy(alpha = overlaySpec.weatherTintAlpha).toArgb())
        }
        return
    }

    val skyPalette = if (scene.solarElevationDeg.isFinite()) {
        resolveContinuousSkyPalette(
            solarElevationDeg = elev,
            isSolarAfternoon = isAfternoon,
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
    val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply {
        shader = LinearGradient(
            0f,
            0f,
            0f,
            SHARP_H.toFloat(),
            intArrayOf(
                skyPalette.stop0.toArgb(),
                skyPalette.stop1.toArgb(),
                skyPalette.stop2.toArgb(),
                skyPalette.stop3.toArgb(),
                skyPalette.stop4.toArgb(),
            ),
            floatArrayOf(0f, 0.24f, 0.52f, 0.78f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, SHARP_W.toFloat(), SHARP_H.toFloat(), skyPaint)
}

private fun decodeAssetDownscaled(context: Context, assetPath: String): Bitmap? = runCatching {
    val opts = BitmapFactory.Options().apply {
        inSampleSize = 4
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    context.assets.open(assetPath).use { stream ->
        BitmapFactory.decodeStream(stream, null, opts)
    }
}.getOrNull()

private fun drawUriToCanvas(
    context: Context,
    uri: String,
    canvas: Canvas,
    targetW: Int,
    targetH: Int,
    fallbackColor: Int,
    paint: Paint,
) {
    canvas.drawColor(fallbackColor)
    if (uri.isBlank()) return
    val decoded = runCatching {
        val opts = BitmapFactory.Options().apply {
            inSampleSize = 4
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val stream = when {
            uri.startsWith("file:///android_asset/") -> {
                context.assets.open(uri.removePrefix("file:///android_asset/"))
            }
            uri.startsWith("file://") -> {
                Uri.parse(uri).path?.let { File(it).inputStream() }
            }
            else -> context.contentResolver.openInputStream(Uri.parse(uri))
        }
        stream?.use { BitmapFactory.decodeStream(it, null, opts) }
    }.getOrNull() ?: return

    drawBitmapCenterCrop(decoded, canvas, targetW, targetH, paint)
    decoded.recycle()
}

private fun drawBitmapCenterCrop(
    source: Bitmap,
    canvas: Canvas,
    targetW: Int,
    targetH: Int,
    paint: Paint,
) {
    val sw = source.width.toFloat().coerceAtLeast(1f)
    val sh = source.height.toFloat().coerceAtLeast(1f)
    val scale = max(targetW / sw, targetH / sh)
    val drawW = sw * scale
    val drawH = sh * scale
    val left = (targetW - drawW) * 0.5f
    val top = (targetH - drawH) * 0.5f
    val dst = android.graphics.RectF(left, top, left + drawW, top + drawH)
    canvas.drawBitmap(source, null, dst, paint)
}
