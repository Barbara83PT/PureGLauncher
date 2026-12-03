package io.pureg.launcher.feature.apps

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import kotlin.math.roundToInt

/**
 * Tratamento monocromático "preto sobre branco" aplicado a um ícone/banner no acabamento
 * [LiquidGlassVariant.MONOCHROME_ADAPTIVE].
 *
 * Nota: o antigo modo `INK_ON_LIGHT_TILE` foi eliminado — pintava todos os píxeis opacos de
 * #181818 e transformava banners/ícones opacos em blocos pretos sólidos.
 */
enum class MonochromeTreatment {
    /** Fundo claro: dessaturação + reforço de contraste (fundo branco, logótipo antracite). */
    LIGHT_BACKGROUND,

    /** Fundo escuro ou cor saturada: dessaturação + inversão de luminância + contraste. */
    DARK_OR_SATURATED,
}

/**
 * Fundo do cartão de apps sem banner 16:9 no MONOCHROME_ADAPTIVE ("preto sobre branco").
 */
val MonochromeTileBackground = Color(0xFFF2F2F2)
val MonochromeTileBackgroundFocused = Color(0xFFFFFFFF)

/** Antracite oficial do conteúdo monocromático (#181818). */
const val MONOCHROME_INK_ARGB: Int = 0xFF181818.toInt()

/**
 * Badge "Telemóvel"/estado em MONOCHROME_ADAPTIVE: cápsula antracite com texto branco.
 * Contraste ~17:1 (WCAG AAA), substituindo o par branco-sobre-branco (1,12:1) detetado.
 */
val MonochromeBadgeContainer = Color(MONOCHROME_INK_ARGB)
val MonochromeBadgeContent = Color(0xFFFFFFFF)

/**
 * Núcleo puro (testável na JVM) da transferência de cor monocromática.
 *
 * A transformação é aplicada **em draw-time** via `ColorFilter.colorMatrix(...)`, nunca
 * gravada no bitmap nem na cache do Coil. O ícone original chega sempre limpo ao Coil e
 * cada variante de tema decide se aplica filtro — evitando que OBSIDIAN_ORIGINAL,
 * TV Material ou Nothing OS herdem ícones monocromáticos de cache.
 *
 * Matrizes (Rec.601, saturação = 0, alpha intacto):
 * - [MonochromeTreatment.LIGHT_BACKGROUND]: `v' = (v - 0.55) * 2.6 + 0.55` — fundo branco
 *   mantém-se branco e o logótipo escurece para antracite (~#181818);
 * - [MonochromeTreatment.DARK_OR_SATURATED]: `v = 1 - v; v' = (v - 0.45) * 2.6 + 0.45` —
 *   fundo escuro/saturado passa a branco e o logótipo claro a preto/antracite.
 *
 * Usar `ColorMatrix` nativo (em vez de conversão por píxeis) evita duplicar bitmaps grandes
 * em memória (<= 2 GB RAM) e impede que ícones opacos colapsem numa cor plana.
 */
object MonochromeIconTransform {

    internal const val LUMA_R = 0.299f
    internal const val LUMA_G = 0.587f
    internal const val LUMA_B = 0.114f

    const val LIGHT_CONTRAST = 3.2f
    const val LIGHT_PIVOT = 0.55f
    const val DARK_CONTRAST = 2.6f
    const val DARK_PIVOT = 0.45f

    /** Verdadeiro apenas no acabamento monocromático "Branco & Preto". */
    fun isMonochromeApplied(variant: LiquidGlassVariant?): Boolean =
        variant == LiquidGlassVariant.MONOCHROME_ADAPTIVE

    /**
     * Verdadeiro quando o tema/variante ativos exigem filtro monocromático.
     * OBSIDIAN_ORIGINAL, CLEAR_GLASS, TV Material e Nothing OS devolvem sempre `false`
     * (os ícones mantêm as cores originais, sem qualquer filtro).
     */
    fun shouldApplyFilter(theme: MenuThemeMode, variant: LiquidGlassVariant?): Boolean =
        theme == MenuThemeMode.LIQUID_GLASS && isMonochromeApplied(variant)

    /** Matriz 4x5 (20 coeficientes) equivalente ao mapeamento por canal. */
    fun colorMatrix(treatment: MonochromeTreatment): ColorMatrix {
        val invert = treatment == MonochromeTreatment.DARK_OR_SATURATED
        val contrast = if (invert) DARK_CONTRAST else LIGHT_CONTRAST
        val pivot = if (invert) DARK_PIVOT else LIGHT_PIVOT
        val sign = if (invert) -1f else 1f
        // v' = sign * contrast * v + offset
        val offset = if (invert) {
            // v' = (1 - v - pivot) * contrast + pivot
            (1f - pivot) * contrast + pivot
        } else {
            // v' = (v - pivot) * contrast + pivot
            pivot * (1f - contrast)
        }
        val r = sign * contrast * LUMA_R
        val g = sign * contrast * LUMA_G
        val b = sign * contrast * LUMA_B
        return ColorMatrix(
            floatArrayOf(
                r, g, b, 0f, offset,
                r, g, b, 0f, offset,
                r, g, b, 0f, offset,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
    }

    /** `ColorFilter` pronto a usar em `AsyncImage(colorFilter = ...)`. */
    fun colorFilter(treatment: MonochromeTreatment): ColorFilter =
        ColorFilter.colorMatrix(colorMatrix(treatment))

    /** Mapeia um pixel ARGB (para testes e perfis pontuais, não usado por frame). */
    fun mapPixel(argb: Int, treatment: MonochromeTreatment): Int {
        val alpha = (argb ushr 24) and 0xFF
        if (alpha == 0) return argb
        val invert = treatment == MonochromeTreatment.DARK_OR_SATURATED
        val contrast = if (invert) DARK_CONTRAST else LIGHT_CONTRAST
        val pivot = if (invert) DARK_PIVOT else LIGHT_PIVOT

        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        var v = LUMA_R * r + LUMA_G * g + LUMA_B * b
        if (invert) {
            v = 1f - v
        }
        v = (v - pivot) * contrast + pivot
        val channel = (v.coerceIn(0f, 1f) * 255f).roundToInt()
        return (alpha shl 24) or (channel shl 16) or (channel shl 8) or channel
    }

    /** Aplica o tratamento a uma cópia do bitmap (pré-visualizações e testes). */
    fun transformBitmap(source: Bitmap, treatment: MonochromeTreatment): Bitmap {
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return source
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        for (index in pixels.indices) {
            pixels[index] = mapPixel(pixels[index], treatment)
        }
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        return output
    }
}

/**
 * Classificador puro (testável na JVM) que decide o tratamento monocromático a partir de uma
 * amostra reduzida (bordas + grelha de interior) do banner/ícone.
 *
 * Regras:
 * - Ícones e banners **opacos** decidem sempre entre [MonochromeTreatment.LIGHT_BACKGROUND]
 *   e [MonochromeTreatment.DARK_OR_SATURATED] — nunca colapsam numa cor plana.
 * - Borda clara e dessaturada → dessaturação + contraste.
 * - Borda escura ou cor saturada → inversão de luminância + contraste.
 * - Sem amostras válidas (glifo totalmente transparente) usa fundo claro por omissão.
 */
object MonochromeEdgeClassifier {
    const val LIGHT_LUMA_THRESHOLD = 0.585f
    const val LIGHT_SATURATION_THRESHOLD = 0.60f
    const val MIN_ALPHA = 64

    /** Fração mínima de amostras opacas para considerar que existe uma superfície/banner. */
    const val MIN_OPAQUE_RATIO = 0.35f

    /**
     * Decisão principal por bordas. Quando o banner é internamente heterogéneo (fundo claro
     * com logótipo escuro, ou o inverso) a média das bordas é ambígua: nesse caso usa-se a
     * borda **dominante** (a mais frequente), que representa o fundo real do banner.
     */
    fun classify(edgePixels: IntArray): MonochromeTreatment {
        if (edgePixels.isEmpty()) return MonochromeTreatment.LIGHT_BACKGROUND
        val borderStats = analyze(edgePixels) ?: return MonochromeTreatment.LIGHT_BACKGROUND
        return decide(borderStats)
    }

    /**
     * Classificação combinada bordas + interior. O interior desempata banners com arte que
     * cobre as margens: se o interior for maioritariamente escuro, o banner é escuro.
     * Nunca devolve uma "cor plana" — a escolha é sempre uma das duas matrizes.
     */
    fun classifyWithInterior(borderPixels: IntArray, interiorPixels: IntArray): MonochromeTreatment {
        val border = analyze(borderPixels)
        val interior = analyze(interiorPixels)
        if (border == null && interior == null) return MonochromeTreatment.LIGHT_BACKGROUND
        if (border == null) return decide(interior!!)
        if (interior == null) return decide(border)
        val byBorder = decide(border)
        val byInterior = decide(interior)
        // Interiores muito claros (>0.80) ou muito escuros (<0.22) são mais fiáveis que a borda.
        return when {
            interior.averageLuma >= 0.80f -> MonochromeTreatment.LIGHT_BACKGROUND
            interior.averageLuma <= 0.22f -> MonochromeTreatment.DARK_OR_SATURATED
            else -> if (byBorder == byInterior) byBorder else byInterior
        }
    }

    private data class Stats(val averageLuma: Float, val averageSaturation: Float, val samples: Int)

    private fun analyze(pixels: IntArray): Stats? {
        var samples = 0
        var lumaSum = 0f
        var saturationSum = 0f
        for (argb in pixels) {
            val alpha = (argb ushr 24) and 0xFF
            if (alpha < MIN_ALPHA) continue
            val r = ((argb ushr 16) and 0xFF) / 255f
            val g = ((argb ushr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            val maxC = maxOf(r, g, b)
            val minC = minOf(r, g, b)
            lumaSum += MonochromeIconTransform.LUMA_R * r +
                MonochromeIconTransform.LUMA_G * g +
                MonochromeIconTransform.LUMA_B * b
            saturationSum += if (maxC > 0f) (maxC - minC) / maxC else 0f
            samples++
        }
        if (samples == 0) return null
        return Stats(lumaSum / samples, saturationSum / samples, samples)
    }

    private fun decide(stats: Stats): MonochromeTreatment {
        return if (
            stats.averageLuma >= LIGHT_LUMA_THRESHOLD &&
            stats.averageSaturation <= LIGHT_SATURATION_THRESHOLD
        ) {
            MonochromeTreatment.LIGHT_BACKGROUND
        } else {
            MonochromeTreatment.DARK_OR_SATURATED
        }
    }
}

/**
 * Cache em memória (por packageName + modo banner/ícone; nunca calculada por frame) da
 * **escolha** de tratamento de cada app.
 *
 * A amostragem acontece uma única vez sobre o bitmap já downsampled: não duplica bitmaps
 * grandes e respeita o Modo Ultra-Leve. O bitmap em cache no Coil permanece sempre original.
 */
object MonochromeIconCache {
    private const val MAX_ENTRIES = 160
    private const val EDGE_SAMPLES_PER_SIDE = 32
    private const val INTERIOR_GRID = 8

    private val cache = object : LinkedHashMap<String, MonochromeTreatment>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MonochromeTreatment>): Boolean =
            size > MAX_ENTRIES
    }

    fun get(packageName: String, preferBanner: Boolean): MonochromeTreatment? {
        if (packageName.isBlank()) return null
        return synchronized(cache) { cache[cacheKey(packageName, preferBanner)] }
    }

    fun record(packageName: String, preferBanner: Boolean, treatment: MonochromeTreatment) {
        if (packageName.isBlank()) return
        synchronized(cache) { cache[cacheKey(packageName, preferBanner)] = treatment }
    }

    /**
     * Amostra bordas + interior do bitmap e grava o tratamento.
     * Bitmaps HARDWARE são ignorados (sem leitura direta de píxeis).
     */
    fun recordBitmapIfNeeded(
        packageName: String,
        preferBanner: Boolean,
        bitmap: Bitmap,
    ) {
        if (packageName.isBlank() || bitmap.isRecycled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) return
        if (get(packageName, preferBanner) != null) return
        val border = sampleBorder(bitmap)
        val interior = sampleInterior(bitmap)
        record(
            packageName,
            preferBanner,
            MonochromeEdgeClassifier.classifyWithInterior(border, interior),
        )
    }

    fun clear() {
        synchronized(cache) { cache.clear() }
    }

    private fun sampleBorder(bitmap: Bitmap): IntArray {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return IntArray(0)
        val capacity = 4 * EDGE_SAMPLES_PER_SIDE + 8
        val samples = IntArray(capacity)
        var index = 0
        val stepX = maxOf(1, width / EDGE_SAMPLES_PER_SIDE)
        val stepY = maxOf(1, height / EDGE_SAMPLES_PER_SIDE)
        var x = 0
        while (x < width && index < capacity - 1) {
            samples[index++] = bitmap.getPixel(x, 0)
            samples[index++] = bitmap.getPixel(x, height - 1)
            x += stepX
        }
        var y = 0
        while (y < height && index < capacity) {
            samples[index++] = bitmap.getPixel(0, y)
            samples[index++] = bitmap.getPixel(width - 1, y)
            y += stepY
        }
        return samples.copyOf(index)
    }

    /** Grelha reduzida do interior: distingue banners claros de escuros sem custo por frame. */
    private fun sampleInterior(bitmap: Bitmap): IntArray {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return IntArray(0)
        val samples = IntArray(INTERIOR_GRID * INTERIOR_GRID)
        var index = 0
        for (row in 0 until INTERIOR_GRID) {
            val iy = (((row + 0.5f) / INTERIOR_GRID) * height).toInt().coerceIn(0, height - 1)
            for (col in 0 until INTERIOR_GRID) {
                val ix = (((col + 0.5f) / INTERIOR_GRID) * width).toInt().coerceIn(0, width - 1)
                samples[index++] = bitmap.getPixel(ix, iy)
            }
        }
        return samples
    }

    private fun cacheKey(packageName: String, preferBanner: Boolean): String =
        "$packageName|${if (preferBanner) "banner" else "icon"}"
}

/**
 * Chave de cache do Coil para ícones de apps.
 *
 * **Nunca** inclui sufixo `_mono`: o bitmap guardado é sempre o original, para que
 * OBSIDIAN_ORIGINAL / TV Material / Nothing OS recuperem imediatamente as cores originais
 * em boxes já atualizadas (as entradas antigas `_mono` deixam de ser pedidas e caem por LRU).
 * O prefixo `app_v2_` invalida as chaves antigas de uma só vez.
 */
object AppIconCacheKey {
    fun build(
        packageName: String,
        activityName: String,
        preferBanner: Boolean,
        padNonAdaptiveIcon: Boolean,
        targetWidthPx: Int,
        targetHeightPx: Int,
        preferRgb565: Boolean,
    ): String {
        val mode = when {
            preferBanner -> "banner"
            padNonAdaptiveIcon -> "icon_pad"
            else -> "icon"
        }
        val format = if (preferRgb565 && preferBanner) "565" else "8888"
        return "app_v2_${packageName}_${activityName}_${mode}_${targetWidthPx}x${targetHeightPx}_$format"
    }

    /** Chaves antigas com sufixo monocromático (apenas para diagnóstico). */
    fun isLegacyMonochromeKey(key: String): Boolean = key.endsWith("_mono")
}
