package io.pureg.launcher.feature.apps

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.compose.runtime.Immutable
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pedido imutável ao Coil 3 para carregar o banner TV ou ícone de uma aplicação
 * já com downsampling estrito para poupar RAM.
 *
 * O bitmap devolvido é **sempre o original**: o filtro monocromático é aplicado em
 * draw-time pelas composables, pelo que a mesma entrada de cache serve todas as variantes.
 */
@Immutable
data class AppIconRequest(
    val packageName: String,
    val activityName: String,
    val preferBanner: Boolean,
    val targetWidthPx: Int,
    val targetHeightPx: Int,
    val preferRgb565: Boolean,
    val padNonAdaptiveIcon: Boolean = false,
)

internal object AppIconCacheKey {
    fun build(
        packageName: String,
        activityName: String,
        preferBanner: Boolean,
        padNonAdaptiveIcon: Boolean,
        targetWidthPx: Int,
        targetHeightPx: Int,
        preferRgb565: Boolean,
    ): String =
        "$packageName|$activityName|$preferBanner|$padNonAdaptiveIcon|${targetWidthPx}x$targetHeightPx|$preferRgb565"
}

class AppIconKeyer : Keyer<AppIconRequest> {
    override fun key(data: AppIconRequest, options: Options): String =
        AppIconCacheKey.build(
            packageName = data.packageName,
            activityName = data.activityName,
            preferBanner = data.preferBanner,
            padNonAdaptiveIcon = data.padNonAdaptiveIcon,
            targetWidthPx = data.targetWidthPx,
            targetHeightPx = data.targetHeightPx,
            preferRgb565 = data.preferRgb565,
        )
}

class AppIconFetcher(
    private val context: Context,
    private val data: AppIconRequest,
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val drawable = loadDrawable() ?: return@withContext null
        val bitmap = drawableToDownsampledBitmap(drawable)
        AdaptiveAccentCache.recordBitmapIfNeeded(data.packageName, bitmap)
        ImageFetchResult(
            image = bitmap.asImage(),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    private fun loadDrawable(): Drawable? {
        val packageManager = context.packageManager
        val component = if (data.activityName.isNotBlank()) {
            ComponentName(data.packageName, data.activityName)
        } else {
            packageManager.getLeanbackLaunchIntentForPackage(data.packageName)?.component
                ?: packageManager.getLaunchIntentForPackage(data.packageName)?.component
        }

        if (data.preferBanner) {
            if (component != null) {
                runCatching { packageManager.getActivityBanner(component) }.getOrNull()?.let { return it }
            }
            runCatching { packageManager.getApplicationBanner(data.packageName) }.getOrNull()?.let { return it }
        }
        if (component != null) {
            runCatching { packageManager.getActivityIcon(component) }.getOrNull()?.let { return it }
        }
        return runCatching { packageManager.getApplicationIcon(data.packageName) }.getOrNull()
    }

    private fun drawableToDownsampledBitmap(drawable: Drawable): Bitmap {
        val maxWidth = data.targetWidthPx.coerceAtLeast(32)
        val maxHeight = data.targetHeightPx.coerceAtLeast(32)

        if (!data.preferBanner && data.padNonAdaptiveIcon) {
            return drawableToNormalizedSquareBitmap(
                drawable = drawable,
                sidePx = min(maxWidth, maxHeight).coerceAtLeast(32),
            )
        }

        val config = resolveTargetBitmapConfig(
            drawable = drawable,
            preferRgb565 = data.preferRgb565,
            preferBanner = data.preferBanner,
        )

        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val source = drawable.bitmap
            if (source.width <= maxWidth && source.height <= maxHeight && source.config == config) {
                return source
            }
        }

        val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxWidth
        val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: maxHeight

        val scale = min(
            maxWidth.toFloat() / intrinsicW.toFloat(),
            maxHeight.toFloat() / intrinsicH.toFloat(),
        ).coerceAtMost(1.0f)

        val targetW = max(1, (intrinsicW * scale).roundToInt().coerceAtMost(maxWidth))
        val targetH = max(1, (intrinsicH * scale).roundToInt().coerceAtMost(maxHeight))

        val bitmap = Bitmap.createBitmap(targetW, targetH, config)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, targetW, targetH)
        drawable.draw(canvas)
        return bitmap
    }

    /**
     * Normaliza o ícone num quadrado `1:1` para modos Quadrado e Redondo:
     * - AdaptiveIconDrawable com fundo opaco preenche todo o quadrado (zona segura já incluída)
     * - Ícones não adaptativos ou transparentes recebem 14% de margem interna centrada sem distorção
     */
    private fun drawableToNormalizedSquareBitmap(drawable: Drawable, sidePx: Int): Bitmap {
        val hasOpaqueAdaptiveBg = drawable is AdaptiveIconDrawable &&
            drawable.background != null &&
            (drawable.background !is ColorDrawable || (drawable.background as ColorDrawable).alpha > 0)

        val isOpaqueBitmap = isDrawableOpaque(drawable)
        val insetPx = if (hasOpaqueAdaptiveBg || isOpaqueBitmap) {
            0
        } else {
            (sidePx * NON_ADAPTIVE_INSET_RATIO).roundToInt()
        }
        val innerSide = max(1, sidePx - (insetPx * 2))

        val drawW: Int
        val drawH: Int
        if (hasOpaqueAdaptiveBg) {
            drawW = sidePx
            drawH = sidePx
        } else {
            val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: innerSide
            val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: innerSide
            val fitScale = min(
                innerSide.toFloat() / intrinsicW.toFloat(),
                innerSide.toFloat() / intrinsicH.toFloat(),
            )
            drawW = max(1, (intrinsicW * fitScale).roundToInt().coerceAtMost(innerSide))
            drawH = max(1, (intrinsicH * fitScale).roundToInt().coerceAtMost(innerSide))
        }

        val targetConfig = if (data.preferRgb565 && hasOpaqueAdaptiveBg) {
            Bitmap.Config.RGB_565
        } else if (data.preferRgb565 && isDrawableOpaque(drawable)) {
            Bitmap.Config.RGB_565
        } else {
            Bitmap.Config.ARGB_8888
        }

        val bitmap = Bitmap.createBitmap(sidePx, sidePx, targetConfig)
        val canvas = Canvas(bitmap)
        if (drawable is AdaptiveIconDrawable && hasOpaqueAdaptiveBg) {
            // Especificação oficial AdaptiveIcon (108dp -> viewport 72dp, bleed = 25% de cada lado):
            // desenhar background e foreground sem a máscara do sistema preenche 100% do mosaico
            // (Círculo/Quadrado/Squircle) sem margens cinzentas e sem cortar nenhum logótipo.
            val bleed = (sidePx * 0.25f).roundToInt()
            drawable.background?.let { bg ->
                bg.setBounds(-bleed, -bleed, sidePx + bleed, sidePx + bleed)
                bg.draw(canvas)
            }
            drawable.foreground?.let { fg ->
                fg.setBounds(-bleed, -bleed, sidePx + bleed, sidePx + bleed)
                fg.draw(canvas)
            }
        } else {
            val left = (sidePx - drawW) / 2
            val top = (sidePx - drawH) / 2
            drawable.setBounds(left, top, left + drawW, top + drawH)
            drawable.draw(canvas)
        }
        return bitmap
    }

    companion object {
        private const val NON_ADAPTIVE_INSET_RATIO = 0.14f

        internal fun resolveTargetBitmapConfig(
            drawable: Drawable,
            preferRgb565: Boolean,
            preferBanner: Boolean,
        ): Bitmap.Config = if (preferRgb565 && (preferBanner || isDrawableOpaque(drawable))) {
            Bitmap.Config.RGB_565
        } else {
            Bitmap.Config.ARGB_8888
        }

        internal fun isDrawableOpaque(drawable: Drawable): Boolean = when (drawable) {
            is AdaptiveIconDrawable ->
                drawable.background != null &&
                    (drawable.background !is ColorDrawable || (drawable.background as ColorDrawable).alpha == 255)
            is BitmapDrawable -> drawable.bitmap != null && !drawable.bitmap.hasAlpha()
            is ColorDrawable -> drawable.alpha == 255
            else -> false
        }
    }

    class Factory(context: Context) : Fetcher.Factory<AppIconRequest> {
        private val appContext = context.applicationContext

        override fun create(
            data: AppIconRequest,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = AppIconFetcher(appContext, data)
    }
}
