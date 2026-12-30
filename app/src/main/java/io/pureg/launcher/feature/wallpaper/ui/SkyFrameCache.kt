package io.pureg.launcher.feature.wallpaper.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition as DomainWeatherCondition
import java.lang.ref.WeakReference
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Especificação de resolução e formato de cor dos bitmaps pré-cozidos (bake) do motor do céu.
 */
internal data class SkyBakeSpec(
    val widthPx: Int,
    val heightPx: Int,
    val useRgb565: Boolean,
    val cloudFeatherWidthPx: Int,
    val cloudFeatherHeightPx: Int,
    val maxAnimatedCloudLayers: Int,
    val preferLowRamAssetDecode: Boolean,
) {
    val bitmapConfig: Bitmap.Config
        get() = if (useRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
}

/**
 * Chave imutável do bake das camadas estáticas do céu (base, ruído, brilho do horizonte,
 * astros/estrelas em baixa RAM e eventual `atmo-tint`/nuvem dobrada).
 */
internal data class SkyStaticBakeKey(
    val primarySkyAsset: SkyPhaseAsset?,
    val secondarySkyAsset: SkyPhaseAsset?,
    val phaseBlendPct: Int,
    val condition: DomainWeatherCondition,
    val solarElevationHalfDeg: Int,
    val isSolarAfternoon: Boolean,
    val sunArcStep: Int,
    val moonPhaseIndex: Int,
    val moonArcStep: Int,
    val isSouthernHemisphere: Boolean,
    val cloudCoverPercent: Int,
    val viewportWidthPx: Int,
    val viewportHeightPx: Int,
    val bakeWidthPx: Int,
    val bakeHeightPx: Int,
    val useRgb565: Boolean,
    val includeNoise: Boolean,
    val includeCelestialInStatic: Boolean,
    val includeAtmoTintInStatic: Boolean,
    val foldUpperClouds: Boolean,
    val foldLowMist: Boolean,
    val foldStormCanopy: Boolean,
    val bitmapsSignature: Int,
)

/**
 * Chave imutável do snapshot único usado quando `isAnimationPaused = true` ou em modo estático
 * (`Automático` <= 2 GB RAM / `Estático`).
 */
internal data class SkyPausedSnapshotKey(
    val staticKey: SkyStaticBakeKey,
    val isAnimated: Boolean,
    val frozenTimeDeciSec: Int,
    val showReadabilityScrim: Boolean,
    val hasLightningFlash: Boolean,
    val lightningBoltPct: Int,
    val lightningAmbientPct: Int,
    val lightningReactivePct: Int,
    val lightningOffsetXPct: Int,
    val lightningFlipX: Boolean,
)

/**
 * Plano de camadas móveis de nuvens/neblina no modo `Animado`.
 * Em dispositivos `<= 2 GB RAM` (`isLowRamHardware`), dobra camadas redundantes para o bake
 * estático e mantém no máximo 1–2 folhas móveis leves sem `saveLayer`.
 */
internal data class AnimatedCloudLayerPlan(
    val animateUpperClouds: Boolean,
    val foldUpperCloudsToStatic: Boolean,
    val animateStormCanopy: Boolean,
    val foldStormCanopyToStatic: Boolean,
    val animateLowMist: Boolean,
    val foldLowMistToStatic: Boolean,
    val enableSecondaryPrecipLayer: Boolean,
    val useSaveLayerRightMask: Boolean,
)

/**
 * Política pura para resolução de cache e número máximo de camadas móveis de nuvens/neblina.
 */
internal object SkyRenderCachePolicy {
    private const val LOW_RAM_BAKE_W = 1280
    private const val LOW_RAM_BAKE_H = 720
    private const val HIGH_RAM_BAKE_W = 1920
    private const val HIGH_RAM_BAKE_H = 1080
    private const val LOW_RAM_CLOUD_W = 960
    private const val LOW_RAM_CLOUD_H = 540
    private const val HIGH_RAM_CLOUD_W = 1280
    private const val HIGH_RAM_CLOUD_H = 720

    fun resolveBakeSpec(
        viewportWidthPx: Int,
        viewportHeightPx: Int,
        isLowRamHardware: Boolean,
    ): SkyBakeSpec {
        val safeW = viewportWidthPx.coerceAtLeast(1)
        val safeH = viewportHeightPx.coerceAtLeast(1)
        val maxW = if (isLowRamHardware) LOW_RAM_BAKE_W else HIGH_RAM_BAKE_W
        val maxH = if (isLowRamHardware) LOW_RAM_BAKE_H else HIGH_RAM_BAKE_H
        val scale = minOf(1f, minOf(maxW.toFloat() / safeW, maxH.toFloat() / safeH))
        val targetW = (safeW * scale).roundToInt().coerceIn(64, maxW)
        val targetH = (safeH * scale).roundToInt().coerceIn(64, maxH)

        return SkyBakeSpec(
            widthPx = targetW,
            heightPx = targetH,
            useRgb565 = isLowRamHardware,
            cloudFeatherWidthPx = if (isLowRamHardware) LOW_RAM_CLOUD_W else HIGH_RAM_CLOUD_W,
            cloudFeatherHeightPx = if (isLowRamHardware) LOW_RAM_CLOUD_H else HIGH_RAM_CLOUD_H,
            maxAnimatedCloudLayers = if (isLowRamHardware) 1 else 3,
            preferLowRamAssetDecode = isLowRamHardware,
        )
    }

    fun resolveAnimatedCloudLayerPlan(
        upperCloudsAlpha: Float,
        denseCanopyAlpha: Float,
        lowMistAlpha: Float,
        hasPrecip: Boolean,
        isLowRamHardware: Boolean,
    ): AnimatedCloudLayerPlan {
        val needUpper = upperCloudsAlpha > 0.008f
        val needDense = denseCanopyAlpha > 0.008f
        val needMist = lowMistAlpha > 0.008f

        if (!isLowRamHardware) {
            return AnimatedCloudLayerPlan(
                animateUpperClouds = needUpper,
                foldUpperCloudsToStatic = false,
                animateStormCanopy = needDense,
                foldStormCanopyToStatic = false,
                animateLowMist = needMist,
                foldLowMistToStatic = false,
                enableSecondaryPrecipLayer = true,
                useSaveLayerRightMask = true,
            )
        }

        // Em <= 2 GB RAM com modo Animado forçado (ex.: Mali-G31 MP2):
        // manter no máximo 1 folha móvel de nuvens/neblina e dobrar as restantes no bake estático,
        // eliminando 4–5 passes full-screen redundantes e removendo saveLayer dispendiosos.
        return when {
            needMist && lowMistAlpha >= 0.55f -> AnimatedCloudLayerPlan(
                animateUpperClouds = false,
                foldUpperCloudsToStatic = needUpper,
                animateStormCanopy = false,
                foldStormCanopyToStatic = needDense,
                animateLowMist = true,
                foldLowMistToStatic = false,
                enableSecondaryPrecipLayer = false,
                useSaveLayerRightMask = false,
            )
            needDense -> AnimatedCloudLayerPlan(
                animateUpperClouds = false,
                foldUpperCloudsToStatic = needUpper,
                animateStormCanopy = true,
                foldStormCanopyToStatic = false,
                animateLowMist = false,
                foldLowMistToStatic = needMist,
                enableSecondaryPrecipLayer = false,
                useSaveLayerRightMask = false,
            )
            needUpper -> AnimatedCloudLayerPlan(
                animateUpperClouds = true,
                foldUpperCloudsToStatic = false,
                animateStormCanopy = false,
                foldStormCanopyToStatic = false,
                animateLowMist = false,
                foldLowMistToStatic = needMist,
                enableSecondaryPrecipLayer = false,
                useSaveLayerRightMask = false,
            )
            needMist -> AnimatedCloudLayerPlan(
                animateUpperClouds = false,
                foldUpperCloudsToStatic = false,
                animateStormCanopy = false,
                foldStormCanopyToStatic = false,
                animateLowMist = true,
                foldLowMistToStatic = false,
                enableSecondaryPrecipLayer = false,
                useSaveLayerRightMask = false,
            )
            else -> AnimatedCloudLayerPlan(
                animateUpperClouds = false,
                foldUpperCloudsToStatic = false,
                animateStormCanopy = false,
                foldStormCanopyToStatic = false,
                animateLowMist = false,
                foldLowMistToStatic = false,
                enableSecondaryPrecipLayer = !hasPrecip,
                useSaveLayerRightMask = false,
            )
        }
    }

    /**
     * Decide se deve utilizar o snapshot único pré-composto:
     * verdadeiro quando a animação está pausada (atrás de Definições/overlays) ou em modo estático.
     */
    fun shouldUseFullFrameSnapshot(
        isAnimated: Boolean,
        isAnimationPaused: Boolean,
    ): Boolean = !isAnimated || isAnimationPaused
}

/**
 * Cache em memória para:
 * 1. Textura pré-cozida das camadas estáticas do céu ([staticSkyBitmap]);
 * 2. Snapshot completo de frame único para modo estático/pausado ([pausedSnapshotBitmap]);
 * 3. Placas de nuvens/neblina com feathering horizontal pré-aplicado ([getPreFeatheredCloudPlate])
 *    para eliminar `ComposeShader` (`BitmapShader` + `LinearGradient` `DST_IN`) por frame.
 *
 * Nunca chama `Bitmap.recycle()` para evitar *race conditions* com a RenderThread; liberta todas
 * as referências em `ON_STOP` e `onDispose`.
 */
internal class SkyFrameCache {
    private var staticKey: SkyStaticBakeKey? = null
    private var staticImage: ImageBitmap? = null

    private var pausedKey: SkyPausedSnapshotKey? = null
    private var pausedImage: ImageBitmap? = null

    private val featherLock = Any()
    private val featherSourceRefs = arrayOfNulls<WeakReference<Bitmap>>(TintFilterSlot.entries.size)
    private val featherMaskFlags = BooleanArray(TintFilterSlot.entries.size)
    private val featherDims = IntArray(TintFilterSlot.entries.size)
    private val featherImages = arrayOfNulls<ImageBitmap>(TintFilterSlot.entries.size)

    private val drawScope = CanvasDrawScope()

    fun getOrBakeStaticSky(
        key: SkyStaticBakeKey,
        spec: SkyBakeSpec,
        density: Density,
        layoutDirection: LayoutDirection,
        drawContent: DrawScope.() -> Unit,
    ): ImageBitmap? {
        val current = staticImage
        if (current != null && staticKey == key) {
            return current
        }
        val baked = renderToBitmap(
            targetWidthPx = spec.widthPx,
            targetHeightPx = spec.heightPx,
            logicalWidthPx = key.viewportWidthPx.toFloat(),
            logicalHeightPx = key.viewportHeightPx.toFloat(),
            config = spec.bitmapConfig,
            density = density,
            layoutDirection = layoutDirection,
            drawContent = drawContent,
        ) ?: return current

        staticKey = key
        staticImage = baked
        return baked
    }

    fun getOrBakePausedSnapshot(
        key: SkyPausedSnapshotKey,
        spec: SkyBakeSpec,
        density: Density,
        layoutDirection: LayoutDirection,
        drawContent: DrawScope.() -> Unit,
    ): ImageBitmap? {
        val current = pausedImage
        if (current != null && pausedKey == key) {
            return current
        }
        val baked = renderToBitmap(
            targetWidthPx = spec.widthPx,
            targetHeightPx = spec.heightPx,
            logicalWidthPx = key.staticKey.viewportWidthPx.toFloat(),
            logicalHeightPx = key.staticKey.viewportHeightPx.toFloat(),
            config = spec.bitmapConfig,
            density = density,
            layoutDirection = layoutDirection,
            drawContent = drawContent,
        ) ?: return current

        pausedKey = key
        pausedImage = baked
        return baked
    }

    fun peekStaticSky(key: SkyStaticBakeKey): ImageBitmap? =
        if (staticKey == key) staticImage else null

    fun releasePausedSnapshot() {
        pausedKey = null
        pausedImage = null
    }

    fun releaseStaticSky() {
        staticKey = null
        staticImage = null
    }

    /**
     * Pré-aplica a máscara horizontal suave da esteira (`CONVEYOR_PANE_MASK_*`) e, opcionalmente,
     * a atenuação direita (`CLOUD_RIGHT_MASK_*` para Aguaceiros) uma única vez numa textura
     * `ARGB_8888` reduzida (ex.: `960×540` em `<= 2 GB RAM`). Nas frames seguintes o render usa
     * apenas um `drawImage` direto sem `ComposeShader` nem `saveLayer`.
     */
    fun getPreFeatheredCloudPlate(
        slot: TintFilterSlot,
        source: ImageBitmap,
        targetWidthPx: Int,
        targetHeightPx: Int,
        applyRightSideMask: Boolean,
    ): ImageBitmap? {
        val androidSrc = runCatching { source.asAndroidBitmap() }.getOrNull() ?: return null
        val safeW = targetWidthPx.coerceIn(64, max(64, androidSrc.width))
        val safeH = targetHeightPx.coerceIn(64, max(64, androidSrc.height))
        val packedDim = (safeW shl 16) or (safeH and 0xFFFF)
        val idx = slot.ordinal

        synchronized(featherLock) {
            val cached = featherImages[idx]
            if (cached != null &&
                featherSourceRefs[idx]?.get() === androidSrc &&
                featherMaskFlags[idx] == applyRightSideMask &&
                featherDims[idx] == packedDim
            ) {
                return cached
            }
        }

        val created = runCatching {
            val out = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            val dstRect = android.graphics.Rect(0, 0, safeW, safeH)
            canvas.drawBitmap(androidSrc, null, dstRect, paint)

            val dstIn = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            paint.xfermode = dstIn
            paint.shader = LinearGradient(
                0f,
                0f,
                safeW.toFloat(),
                0f,
                CONVEYOR_FEATHER_MASK_COLORS,
                CONVEYOR_FEATHER_MASK_STOPS,
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, 0f, safeW.toFloat(), safeH.toFloat(), paint)

            if (applyRightSideMask) {
                paint.shader = LinearGradient(
                    0f,
                    0f,
                    safeW.toFloat(),
                    0f,
                    CLOUD_RIGHT_FEATHER_COLORS,
                    CLOUD_RIGHT_FEATHER_STOPS,
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, safeW.toFloat(), safeH.toFloat(), paint)
            }
            paint.shader = null
            paint.xfermode = null
            out.prepareToDraw()
            out.asImageBitmap()
        }.getOrNull() ?: return null

        synchronized(featherLock) {
            featherSourceRefs[idx] = WeakReference(androidSrc)
            featherMaskFlags[idx] = applyRightSideMask
            featherDims[idx] = packedDim
            featherImages[idx] = created
        }
        return created
    }

    fun clear() {
        releaseStaticSky()
        releasePausedSnapshot()
        synchronized(featherLock) {
            featherSourceRefs.fill(null)
            featherMaskFlags.fill(false)
            featherDims.fill(0)
            featherImages.fill(null)
        }
    }

    private fun renderToBitmap(
        targetWidthPx: Int,
        targetHeightPx: Int,
        logicalWidthPx: Float,
        logicalHeightPx: Float,
        config: Bitmap.Config,
        density: Density,
        layoutDirection: LayoutDirection,
        drawContent: DrawScope.() -> Unit,
    ): ImageBitmap? {
        if (targetWidthPx <= 0 || targetHeightPx <= 0 || logicalWidthPx <= 0f || logicalHeightPx <= 0f) {
            return null
        }
        return runCatching {
            val bitmap = Bitmap.createBitmap(targetWidthPx, targetHeightPx, config)
            val androidCanvas = AndroidCanvas(bitmap)
            val scaleX = targetWidthPx.toFloat() / logicalWidthPx
            val scaleY = targetHeightPx.toFloat() / logicalHeightPx
            androidCanvas.save()
            androidCanvas.scale(scaleX, scaleY)
            val composeCanvas = ComposeCanvas(androidCanvas)
            drawScope.draw(
                density = density,
                layoutDirection = layoutDirection,
                canvas = composeCanvas,
                size = Size(logicalWidthPx, logicalHeightPx),
            ) {
                drawContent()
            }
            androidCanvas.restore()
            bitmap.prepareToDraw()
            bitmap.asImageBitmap()
        }.getOrNull()
    }
}

internal fun computeSkyBitmapsSignature(bitmaps: ActiveMinimalSkyBitmaps): Int {
    var result = System.identityHashCode(bitmaps.primarySky)
    result = 31 * result + System.identityHashCode(bitmaps.secondarySky)
    result = 31 * result + System.identityHashCode(bitmaps.sunDay)
    result = 31 * result + System.identityHashCode(bitmaps.sunGolden)
    result = 31 * result + System.identityHashCode(bitmaps.moon?.image)
    result = 31 * result + System.identityHashCode(bitmaps.upperClouds)
    result = 31 * result + System.identityHashCode(bitmaps.stormCanopy)
    result = 31 * result + System.identityHashCode(bitmaps.lowMist)
    result = 31 * result + System.identityHashCode(bitmaps.forkedLightning)
    result = 31 * result + System.identityHashCode(bitmaps.rainCurtains)
    result = 31 * result + System.identityHashCode(bitmaps.winterSnow)
    return result
}

// Mesmas paragens da esteira contínua (P = 1.6*W, sobreposição O/P = 0.1875)
private val CONVEYOR_FEATHER_MASK_STOPS = floatArrayOf(0f, 0.09375f, 0.1875f, 0.8125f, 0.90625f, 1f)
private val CONVEYOR_FEATHER_MASK_COLORS = intArrayOf(
    0x00000000,
    0x80000000.toInt(),
    0xFF000000.toInt(),
    0xFF000000.toInt(),
    0x80000000.toInt(),
    0x00000000,
)
private val CLOUD_RIGHT_FEATHER_STOPS = floatArrayOf(0f, 0.46f, 1f)
private val CLOUD_RIGHT_FEATHER_COLORS = intArrayOf(
    0x2E000000,
    0xF5000000.toInt(),
    0xFF000000.toInt(),
)
