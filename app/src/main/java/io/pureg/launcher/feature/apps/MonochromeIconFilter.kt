package io.pureg.launcher.feature.apps

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.Color
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import kotlin.math.roundToInt

/**
 * Tratamento monocromático "preto sobre branco" calculado para o banner/ícone de uma app
 * no acabamento [LiquidGlassVariant.MONOCHROME_ADAPTIVE].
 */
enum class MonochromeTreatment {
    /** Borda clara e dessaturada (fundo branco): dessaturação + contraste forte. */
    LIGHT_BACKGROUND,

    /** Borda escura ou colorido saturado: dessaturação + inversão de luminância + contraste. */
    DARK_OR_SATURATED,

    /**
     * Sem bordas opacas (ícone adaptativo/glifo transparente, ex.: Definições, Galeria,
     * Porta 5555): o glifo passa a silhueta antracite #181818, preservando o alpha, sobre
     * o fundo branco uniforme do cartão.
     */
    INK_ON_LIGHT_TILE,
}

/**
 * Fundo do cartão de apps sem banner 16:9 no MONOCHROME_ADAPTIVE ("preto sobre branco"):
 * branco uniforme com o ícone central em monocromático escuro.
 */
val MonochromeTileBackground = Color(0xFFF2F2F2)
val MonochromeTileBackgroundFocused = Color(0xFFFFFFFF)

/** Antracite oficial do conteúdo monocromático (#181818). */
const val MONOCHROME_INK_ARGB: Int = 0xFF181818.toInt()

/**
 * Núcleo puro (testável na JVM) da transferência de cor monocromática, aplicado por pixéis
 * em lote sobre o bitmap no [AppIconFetcher] (uma única vez por app, [Dispatchers.Default]).
 *
 * Função por canal (Rec.601, saturação = 0):
 * - [MonochromeTreatment.LIGHT_BACKGROUND]: `v' = (v - 0.55) * 2.6 + 0.55` — fundo branco
 *   mantém-se branco e o logótipo colorido/acinzentado escurece para antracite;
 * - [MonochromeTreatment.DARK_OR_SATURATED]: `v = 1 - v; v' = (v - 0.45) * 2.6 + 0.45` —
 *   fundo escuro/saturado passa a branco e o logótipo claro a preto/antracite;
 * - [MonochromeTreatment.INK_ON_LIGHT_TILE]: `rgb = #181818` (silhueta, alpha intacto).
 *
 * Implementado por pixéis em Kotlin em vez de `ColorMatrixColorFilter` porque algumas
 * GPUs/pipelines de TV aplicam mal coeficientes negativos no filtro (diagnóstico na box
 * Google TV Streamer: matriz neutra correta, matriz de inversão → preto sólido, tanto em
 * render-time como em raster CPU). O resultado é idêntico a uma ColorMatrix linear, sem
 * qualquer dependência do pipeline gráfico, e sem bitmaps temporários extra.
 */
object MonochromeIconTransform {

    internal const val LUMA_R = 0.299f
    internal const val LUMA_G = 0.587f
    internal const val LUMA_B = 0.114f

    const val LIGHT_CONTRAST = 2.6f
    const val LIGHT_PIVOT = 0.55f
    const val DARK_CONTRAST = 2.6f
    const val DARK_PIVOT = 0.45f

    /** Verdadeiro quando o acabamento ativo é o monocromático "Branco & Preto"; os restantes
     * (OBSIDIAN_ORIGINAL com cores originais sem filtro, CLEAR_GLASS, TV Material e Nothing
     * OS) devolvem false. */
    fun isMonochromeApplied(variant: LiquidGlassVariant?): Boolean =
        variant == LiquidGlassVariant.MONOCHROME_ADAPTIVE

    /** Mapeia um pixel ARGB para o monocromático escuro/claro, preservando o alpha. */
    fun mapPixel(argb: Int, treatment: MonochromeTreatment): Int {
        val alpha = (argb ushr 24) and 0xFF
        if (alpha == 0) return argb
        if (treatment == MonochromeTreatment.INK_ON_LIGHT_TILE) {
            return (alpha shl 24) or (MONOCHROME_INK_ARGB and 0x00FFFFFF)
        }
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

    /**
     * Aplica o tratamento em lote sobre uma cópia do bitmap (o original fica elegível para
     * GC; o Coil só cacheia o resultado, sem duplicação retida em memória).
     */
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
 * Classificador puro (testável na JVM) que decide o tratamento monocromático a partir de
 * uma amostra das bordas do banner/ícone:
 * - nenhuma borda opaca (ícone adaptativo/glifo sem banner 16:9 — Definições, Galeria,
 *   Porta 5555, sideload) → [MonochromeTreatment.INK_ON_LIGHT_TILE];
 * - bordas claras e dessaturadas → [MonochromeTreatment.LIGHT_BACKGROUND];
 * - bordas escuras ou saturadas → [MonochromeTreatment.DARK_OR_SATURATED].
 */
object MonochromeEdgeClassifier {
    const val LIGHT_LUMA_THRESHOLD = 0.585f
    const val LIGHT_SATURATION_THRESHOLD = 0.60f
    const val MIN_ALPHA = 64

    /** Fração mínima de amostras opacas para considerar que existe uma superfície/banner. */
    const val MIN_OPAQUE_RATIO = 0.35f

    fun classify(edgePixels: IntArray): MonochromeTreatment {
        if (edgePixels.isEmpty()) return MonochromeTreatment.INK_ON_LIGHT_TILE
        var samples = 0
        var opaque = 0
        for (argb in edgePixels) {
            val alpha = (argb ushr 24) and 0xFF
            if (alpha >= MIN_ALPHA) opaque++
        }
        if (opaque == 0) return MonochromeTreatment.INK_ON_LIGHT_TILE
        var lumaSum = 0f
        var saturationSum = 0f
        for (argb in edgePixels) {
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
        if (samples == 0) return MonochromeTreatment.INK_ON_LIGHT_TILE
        // Bordas quase todas transparentes: o conteúdo é um glifo solto, não um banner 16:9.
        val opaqueRatio = opaque.toFloat() / edgePixels.size.toFloat()
        if (opaqueRatio < MIN_OPAQUE_RATIO) return MonochromeTreatment.INK_ON_LIGHT_TILE

        val averageLuma = lumaSum / samples
        val averageSaturation = saturationSum / samples
        return if (
            averageLuma >= LIGHT_LUMA_THRESHOLD &&
            averageSaturation <= LIGHT_SATURATION_THRESHOLD
        ) {
            MonochromeTreatment.LIGHT_BACKGROUND
        } else {
            MonochromeTreatment.DARK_OR_SATURATED
        }
    }
}

/**
 * Cache em memória (por packageName + modo banner/ícone; nunca calculada por frame) do
 * tratamento monocromático de cada app. A amostragem das bordas acontece uma única vez, em
 * [AppIconFetcher] (Dispatchers.Default), sobre o bitmap já downsampled — sem duplicar
 * bitmaps grandes e respeitando o Modo Ultra-Leve.
 */
object MonochromeIconCache {
    private const val MAX_ENTRIES = 160
    private const val EDGE_SAMPLES_PER_SIDE = 32

    // LRU simples sobre LinkedHashMap (acesso por ordem de uso, JUnit-friendly, sem android.util).
    private val cache = object : LinkedHashMap<String, MonochromeTreatment>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MonochromeTreatment>): Boolean =
            size > MAX_ENTRIES
    }

    fun get(packageName: String, preferBanner: Boolean): MonochromeTreatment? {
        if (packageName.isBlank()) return null
        return synchronized(cache) { cache.get(cacheKey(packageName, preferBanner)) }
    }

    fun record(packageName: String, preferBanner: Boolean, treatment: MonochromeTreatment) {
        if (packageName.isBlank()) return
        synchronized(cache) { cache.put(cacheKey(packageName, preferBanner), treatment) }
    }

    /**
     * Amostra as bordas (topo/base/esquerda/direita, ~32 amostras por lado) do bitmap e
     * grava o tratamento. Bitmaps HARDWARE são ignorados (sem leitura direta de pixéis).
     * Ícones sem banner 16:9 são classificados normalmente: um glifo transparente (Definições,
     * Galeria, Porta 5555) cai em [MonochromeTreatment.INK_ON_LIGHT_TILE] por não ter bordas
     * opacas; um ícone adaptativo com fundo opaco segue a luminância dessas bordas.
     */
    fun recordBitmapIfNeeded(
        packageName: String,
        preferBanner: Boolean,
        bitmap: Bitmap,
    ) {
        if (packageName.isBlank() || bitmap.isRecycled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) return
        if (get(packageName, preferBanner) != null) return
        record(packageName, preferBanner, MonochromeEdgeClassifier.classify(sampleEdges(bitmap)))
    }

    fun clear() {
        synchronized(cache) { cache.clear() }
    }

    private fun sampleEdges(bitmap: Bitmap): IntArray {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return IntArray(0)
        val stepX = maxOf(1, width / EDGE_SAMPLES_PER_SIDE)
        val stepY = maxOf(1, height / EDGE_SAMPLES_PER_SIDE)
        val capacity = 4 * EDGE_SAMPLES_PER_SIDE + 8
        val samples = IntArray(capacity)
        var index = 0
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

    private fun cacheKey(packageName: String, preferBanner: Boolean): String =
        "$packageName|${if (preferBanner) "banner" else "icon"}"
}
