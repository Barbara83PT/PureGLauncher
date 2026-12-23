package io.pureg.launcher.ui.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicMediaIslandEqualizerTest {

    @Test
    fun `alturas organicas permanecem dentro de min e max ao longo do tempo`() {
        for (step in 0..600) {
            val t = step * 0.05
            for (bar in 0 until EQUALIZER_BAR_COUNT) {
                val value = computeOrganicEqualizerFraction(
                    barIndex = bar,
                    elapsedSeconds = t,
                    isPlaying = true,
                    animate = true,
                )
                assertTrue(
                    "Barra $bar no instante $t fora do intervalo [$EQUALIZER_MIN_FRACTION, $EQUALIZER_MAX_FRACTION]: $value",
                    value in EQUALIZER_MIN_FRACTION..EQUALIZER_MAX_FRACTION,
                )
            }
        }
    }

    @Test
    fun `barras variam entre si e nao ficam sincronizadas em ciclo curto`() {
        val sampleAtT0 = List(EQUALIZER_BAR_COUNT) { bar ->
            computeOrganicEqualizerFraction(bar, 0.25, isPlaying = true, animate = true)
        }
        assertTrue(
            "As barras devem apresentar alturas distintas no mesmo instante",
            sampleAtT0.distinct().size >= 3,
        )

        // Verifica também que a média temporal muda entre 0.25s e 1.25s (não é ciclo curto de 1s)
        val sampleAtT1 = List(EQUALIZER_BAR_COUNT) { bar ->
            computeOrganicEqualizerFraction(bar, 1.25, isPlaying = true, animate = true)
        }
        val maxDiff = sampleAtT0.zip(sampleAtT1).maxOf { (a, b) -> kotlin.math.abs(a - b) }
        assertTrue("Padrão multi-harmónico não deve repetir exatamente após 1s (diff=$maxDiff)", maxDiff > 0.05f)
    }

    @Test
    fun `estado em pausa e calmo baixo e independente do tempo`() {
        for (bar in 0 until EQUALIZER_BAR_COUNT) {
            val pausedT0 = computeOrganicEqualizerFraction(bar, 0.0, isPlaying = false, animate = true)
            val pausedT5 = computeOrganicEqualizerFraction(bar, 5.7, isPlaying = false, animate = true)
            val pausedUltra = computeOrganicEqualizerFraction(bar, 12.3, isPlaying = false, animate = false)

            assertEquals(EQUALIZER_PAUSED_FRACTIONS[bar], pausedT0, 0.0001f)
            assertEquals(pausedT0, pausedT5, 0.0001f)
            assertEquals(pausedT0, pausedUltra, 0.0001f)
            assertTrue(
                "Altura em pausa deve ser baixa e legível: $pausedT0",
                pausedT0 in EQUALIZER_MIN_FRACTION..0.32f,
            )
        }
    }

    @Test
    fun `modo ultraLight a tocar devolve valores estaticos sem depender do tempo`() {
        for (bar in 0 until EQUALIZER_BAR_COUNT) {
            val v0 = computeOrganicEqualizerFraction(bar, 0.0, isPlaying = true, animate = false)
            val v1 = computeOrganicEqualizerFraction(bar, 3.4, isPlaying = true, animate = false)
            assertEquals(EQUALIZER_ULTRA_LIGHT_PLAYING_FRACTIONS[bar], v0, 0.0001f)
            assertEquals(v0, v1, 0.0001f)
        }
    }

    @Test
    fun `indices fora de alcance sao protegidos com coerceIn`() {
        val low = computeOrganicEqualizerFraction(-2, 1.0, isPlaying = true, animate = true)
        val high = computeOrganicEqualizerFraction(99, 1.0, isPlaying = true, animate = true)
        assertTrue(low in EQUALIZER_MIN_FRACTION..EQUALIZER_MAX_FRACTION)
        assertTrue(high in EQUALIZER_MIN_FRACTION..EQUALIZER_MAX_FRACTION)
    }

    @Test
    fun `contrato estrutural sem InfiniteTransition nem accentSequence inseguro`() {
        val root = generateSequence(File(".").canonicalFile) { it.parentFile }
            .first { File(it, "app/src/main/java/io/pureg/launcher/ui/components/DynamicMediaIsland.kt").exists() }
        val src = File(root, "app/src/main/java/io/pureg/launcher/ui/components/DynamicMediaIsland.kt").readText()
        assertTrue(src.contains("basicMarquee("))
        assertTrue(src.contains("barFractionStates[index].value"))
        assertTrue(src.contains("lockedCollapsedWidthPx"))
        assertTrue(src.contains("220.dp"))
        assertFalse("Não deve usar InfiniteTransition no equalizador orgânico", src.contains("rememberInfiniteTransition"))
        assertFalse("Não deve usar monoPalette.accentSequence (apenas 2 cores para 4 barras)", src.contains("monoPalette.accentSequence"))
        assertTrue("Nothing deve permanecer monocromático sem verde", src.contains("isNothing -> listOf("))
    }
}
