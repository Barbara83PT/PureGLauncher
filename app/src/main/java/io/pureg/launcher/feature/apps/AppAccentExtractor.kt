package io.pureg.launcher.feature.apps

import android.graphics.Bitmap
import android.os.Build
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import io.pureg.launcher.ui.theme.PureGTokens
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Par de cores dominantes luminosas extraídas do ícone/banner de uma aplicação
 * para personalizar o anel Fresnel de foco sem blocos brancos opacos.
 */
@Immutable
data class AppAccentPair(
    val primaryArgb: Int,
    val secondaryArgb: Int,
) {
    val primaryColor: Color get() = Color(primaryArgb)
    val secondaryColor: Color get() = Color(secondaryArgb)
}

/**
 * Núcleo puro (testável na JVM) para extrair duas cores vibrantes e legíveis
 * a partir de uma amostra reduzida de pixéis ARGB.
 */
object AppAccentExtractor {

    const val DEFAULT_PRIMARY_ARGB: Int = 0xFF8AB4F8.toInt()
    const val DEFAULT_SECONDARY_ARGB: Int = 0xFFB5A8FF.toInt()
    private const val HUE_BINS = 24

    fun extractDominantAccents(
        pixels: IntArray,
        fallbackPrimaryArgb: Int = DEFAULT_PRIMARY_ARGB,
        fallbackSecondaryArgb: Int = DEFAULT_SECONDARY_ARGB,
    ): AppAccentPair {
        if (pixels.isEmpty()) {
            return AppAccentPair(fallbackPrimaryArgb, fallbackSecondaryArgb)
        }

        val binWeight = FloatArray(HUE_BINS)
        val binR = FloatArray(HUE_BINS)
        val binG = FloatArray(HUE_BINS)
        val binB = FloatArray(HUE_BINS)

        for (argb in pixels) {
            val alpha = (argb ushr 24) and 0xFF
            if (alpha < 96) continue

            val r = ((argb ushr 16) and 0xFF) / 255f
            val g = ((argb ushr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f

            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val delta = maxC - minC

            // Ignorar fundos pretos, brancos ou cinzentos sem croma relevante.
            if (maxC < 0.16f) continue
            val sat = if (maxC > 0f) delta / maxC else 0f
            if (sat < 0.22f) continue
            if (maxC > 0.94f && sat < 0.28f) continue

            val hueDeg = computeHueDegrees(r, g, b, maxC, delta)
            val bin = ((hueDeg / 360f) * HUE_BINS).toInt().coerceIn(0, HUE_BINS - 1)
            val weight = (sat * sat) * (0.4f + 0.6f * maxC) * (alpha / 255f)

            binWeight[bin] += weight
            binR[bin] += r * weight
            binG[bin] += g * weight
            binB[bin] += b * weight
        }

        var bestBin = -1
        var bestWeight = 0f
        for (i in 0 until HUE_BINS) {
            if (binWeight[i] > bestWeight) {
                bestWeight = binWeight[i]
                bestBin = i
            }
        }

        if (bestBin < 0 || bestWeight <= 0.05f) {
            return AppAccentPair(fallbackPrimaryArgb, fallbackSecondaryArgb)
        }

        val primaryArgb = boostForDarkTvFocus(
            r = binR[bestBin] / bestWeight,
            g = binG[bestBin] / bestWeight,
            b = binB[bestBin] / bestWeight,
        )

        var secondBin = -1
        var secondScore = 0f
        for (i in 0 until HUE_BINS) {
            if (binWeight[i] <= bestWeight * 0.22f) continue
            val dist = circularBinDistance(i, bestBin, HUE_BINS)
            if (dist < 2) continue
            val score = binWeight[i] * (0.6f + 0.4f * (dist / (HUE_BINS * 0.5f)))
            if (score > secondScore) {
                secondScore = score
                secondBin = i
            }
        }

        val secondaryArgb = if (secondBin >= 0 && binWeight[secondBin] > 0f) {
            boostForDarkTvFocus(
                r = binR[secondBin] / binWeight[secondBin],
                g = binG[secondBin] / binWeight[secondBin],
                b = binB[secondBin] / binWeight[secondBin],
            )
        } else {
            tintHarmonizedSecondary(primaryArgb)
        }

        return AppAccentPair(
            primaryArgb = primaryArgb,
            secondaryArgb = secondaryArgb,
        )
    }

    private fun computeHueDegrees(
        r: Float,
        g: Float,
        b: Float,
        maxC: Float,
        delta: Float,
    ): Float {
        if (delta <= 1e-5f) return 0f
        val raw = when (maxC) {
            r -> ((g - b) / delta) % 6f
            g -> ((b - r) / delta) + 2f
            else -> ((r - g) / delta) + 4f
        }
        val deg = raw * 60f
        return if (deg < 0f) deg + 360f else deg
    }

    private fun circularBinDistance(a: Int, b: Int, total: Int): Int {
        val diff = abs(a - b)
        return min(diff, total - diff)
    }

    /**
     * Garante brilho mínimo e suavidade pastel/luminosa para o contorno de foco
     * continuar nítido sobre fundos escuros sem saturar em branco puro.
     */
    private fun boostForDarkTvFocus(r: Float, g: Float, b: Float): Int {
        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val lift = if (luma < 0.62f) {
            ((0.62f - luma) * 0.85f).coerceIn(0f, 0.55f)
        } else {
            0.12f
        }
        val outR = (r + (1f - r) * lift).coerceIn(0.32f, 0.98f)
        val outG = (g + (1f - g) * lift).coerceIn(0.32f, 0.98f)
        val outB = (b + (1f - b) * lift).coerceIn(0.32f, 0.98f)
        return (0xFF shl 24) or
            ((outR * 255f).toInt() shl 16) or
            ((outG * 255f).toInt() shl 8) or
            (outB * 255f).toInt()
    }

    private fun tintHarmonizedSecondary(primaryArgb: Int): Int {
        val r = ((primaryArgb ushr 16) and 0xFF) / 255f
        val g = ((primaryArgb ushr 8) and 0xFF) / 255f
        val b = (primaryArgb and 0xFF) / 255f
        val outR = (r * 0.76f + 0.24f).coerceIn(0.36f, 0.98f)
        val outG = (g * 0.78f + 0.22f).coerceIn(0.36f, 0.98f)
        val outB = (b * 0.84f + 0.16f).coerceIn(0.36f, 0.98f)
        return (0xFF shl 24) or
            ((outR * 255f).toInt() shl 16) or
            ((outG * 255f).toInt() shl 8) or
            (outB * 255f).toInt()
    }
}

/**
 * Cache em memória minúscula (`<= 96` entradas, `< 4 KB`) com as cores de destaque
 * de cada pacote instalado, preenchida em `Dispatchers.IO` durante o carregamento do ícone.
 */
object AdaptiveAccentCache {
    private const val MAX_ENTRIES = 96
    private const val SAMPLE_GRID = 14

    private val cache = object : LruCache<String, AppAccentPair>(MAX_ENTRIES) {}

    val defaultPair = AppAccentPair(
        primaryArgb = PureGTokens.BrandBlue.toArgbInt(),
        secondaryArgb = PureGTokens.BrandCyan.toArgbInt(),
    )

    fun get(packageName: String?): AppAccentPair {
        if (packageName.isNullOrBlank()) return defaultPair
        return synchronized(cache) { cache.get(packageName) } ?: defaultPair
    }

    fun getOrNull(packageName: String?): AppAccentPair? {
        if (packageName.isNullOrBlank()) return null
        return synchronized(cache) { cache.get(packageName) }
    }

    fun recordBitmapIfNeeded(packageName: String, bitmap: Bitmap) {
        if (packageName.isBlank() || bitmap.isRecycled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            return
        }
        val existing = synchronized(cache) { cache.get(packageName) }
        if (existing != null) return

        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return

        val stepX = max(1, width / SAMPLE_GRID)
        val stepY = max(1, height / SAMPLE_GRID)
        val cols = (width + stepX - 1) / stepX
        val rows = (height + stepY - 1) / stepY
        val samples = IntArray(cols * rows)
        var idx = 0
        var y = 0
        while (y < height && idx < samples.size) {
            var x = 0
            while (x < width && idx < samples.size) {
                samples[idx++] = bitmap.getPixel(x, y)
                x += stepX
            }
            y += stepY
        }

        val pair = AppAccentExtractor.extractDominantAccents(
            pixels = samples.copyOf(idx),
            fallbackPrimaryArgb = defaultPair.primaryArgb,
            fallbackSecondaryArgb = defaultPair.secondaryArgb,
        )
        synchronized(cache) {
            cache.put(packageName, pair)
        }
    }

    fun clear() {
        synchronized(cache) {
            cache.evictAll()
        }
    }
}

private fun Color.toArgbInt(): Int {
    val a = (alpha * 255f).toInt().coerceIn(0, 255)
    val r = (red * 255f).toInt().coerceIn(0, 255)
    val g = (green * 255f).toInt().coerceIn(0, 255)
    val b = (blue * 255f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}
