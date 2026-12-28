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
    fun `marquee GPU desativa scroll para texto curto e faz loop continuo sem saltos para texto longo`() {
        assertEquals(48f, MARQUEE_GAP_DP, 0.001f)
        assertTrue(MARQUEE_VELOCITY_DP_PER_SEC in 28f..34f)
        assertEquals(14f, MARQUEE_FADE_EDGE_DP, 0.001f)
        assertEquals(1500L, MARQUEE_INITIAL_PAUSE_MS)

        // Texto curto (<= container): estático, zero scroll, zero fade
        val exactFit = computeMarqueeLoopSpec(textWidthPx = 120, containerWidthPx = 120, gapPx = 48f)
        assertFalse(exactFit.shouldScroll)
        assertEquals(0f, exactFit.cycleDistancePx, 0.0001f)

        val shortText = computeMarqueeLoopSpec(textWidthPx = 80, containerWidthPx = 150, gapPx = 48f)
        assertFalse(shortText.shouldScroll)
        assertEquals(0f, shortText.cycleDistancePx, 0.0001f)

        // Texto longo (> container): loop contínuo = textWidth + gap
        val longText = computeMarqueeLoopSpec(textWidthPx = 300, containerWidthPx = 140, gapPx = 48f)
        assertTrue(longText.shouldScroll)
        assertEquals(348f, longText.cycleDistancePx, 0.0001f)
        assertEquals(48f, longText.gapPx, 0.0001f)

        // Velocidade constante linear subpixel + wrap contínuo sem salto
        val v = 64f
        assertEquals(0f, computeMarqueeOffsetPx(0f, v, longText.cycleDistancePx), 0.0001f)
        assertEquals(32f, computeMarqueeOffsetPx(0.5f, v, longText.cycleDistancePx), 0.0001f)
        val justAfterCycle = computeMarqueeOffsetPx(longText.cycleDistancePx / v + 0.1f, v, longText.cycleDistancePx)
        assertEquals(6.4f, justAfterCycle, 0.001f)

        // Progresso do fade inicial: 0 no início (primeira letra nítida), 1 após avançar fadeEdgePx
        assertEquals(0f, computeMarqueeFadeProgress(0f, fadeEdgePx = 28f), 0.0001f)
        assertEquals(0.5f, computeMarqueeFadeProgress(14f, fadeEdgePx = 28f), 0.0001f)
        assertEquals(1f, computeMarqueeFadeProgress(40f, fadeEdgePx = 28f), 0.0001f)

        // Reset ao mudar de faixa
        val trackA = "Track A" to "Artist A · App"
        val trackB = "Track B" to "Artist B · App"
        assertTrue(shouldResetMarqueeOnTrackChange(null, trackA))
        assertFalse(shouldResetMarqueeOnTrackChange(trackA, trackA))
        assertTrue(shouldResetMarqueeOnTrackChange(trackA, trackB))
    }

    @Test
    fun `contrato estrutural sem InfiniteTransition nem accentSequence inseguro`() {
        val root = generateSequence(File(".").canonicalFile) { it.parentFile }
            .first { File(it, "app/src/main/java/io/pureg/launcher/ui/components/DynamicMediaIsland.kt").exists() }
        val src = File(root, "app/src/main/java/io/pureg/launcher/ui/components/DynamicMediaIsland.kt").readText()
        assertFalse("basicMarquee deve ser substituído por SmoothGpuMarqueeText", src.contains("basicMarquee("))
        assertTrue(src.contains("SmoothGpuMarqueeText("))
        assertTrue(src.contains("Constraints.Infinity"))
        assertTrue(src.contains("CompositingStrategy.Offscreen"))
        assertTrue(src.contains("BlendMode.DstIn"))
        assertTrue(src.contains("repeatOnLifecycle(Lifecycle.State.STARTED)"))
        assertTrue(src.contains("barFractionStates[index].value"))
        assertTrue(src.contains("lockedCollapsedWidthPx"))
        assertTrue(src.contains("220.dp"))
        assertFalse("Não deve usar InfiniteTransition no equalizador orgânico", src.contains("rememberInfiniteTransition"))
        assertFalse("Não deve usar monoPalette.accentSequence (apenas 2 cores para 4 barras)", src.contains("monoPalette.accentSequence"))
        assertTrue("Nothing deve permanecer monocromático sem verde", src.contains("isNothing -> listOf("))
    }

    @Test
    fun `shouldAutoCollapseExpandedIsland aguarda tentativa de foco inicial apos withFrameNanos`() {
        assertFalse(
            "Não deve colapsar antes da primeira tentativa de foco",
            shouldAutoCollapseExpandedIsland(
                isExpanded = true,
                containerHasFocus = false,
                initialFocusAttempted = false,
            ),
        )
        assertFalse(
            "Não deve colapsar enquanto o contentor tiver foco",
            shouldAutoCollapseExpandedIsland(
                isExpanded = true,
                containerHasFocus = true,
                initialFocusAttempted = true,
            ),
        )
        assertTrue(
            "Deve colapsar quando perdeu foco após tentativa inicial",
            shouldAutoCollapseExpandedIsland(
                isExpanded = true,
                containerHasFocus = false,
                initialFocusAttempted = true,
            ),
        )
        assertFalse(
            "Não deve colapsar se já estiver fechada",
            shouldAutoCollapseExpandedIsland(
                isExpanded = false,
                containerHasFocus = false,
                initialFocusAttempted = true,
            ),
        )
    }

    @Test
    fun `DynamicMediaIsland aguarda frame ao expandir e restaura foco se abrir app falhar`() {
        val root = generateSequence(File(".").canonicalFile) { it.parentFile }
            .first { File(it, "app/src/main/java/io/pureg/launcher/ui/components/DynamicMediaIsland.kt").exists() }
        val src = File(root, "app/src/main/java/io/pureg/launcher/ui/components/DynamicMediaIsland.kt").readText()
        assertTrue(
            "Deve aguardar withFrameNanos antes de pedir foco ao playPause",
            src.contains("withFrameNanos { }") && src.contains("playPauseFocusRequester.requestFocus()"),
        )
        assertTrue(
            "Deve restaurar foco para collapsedFocusRequester quando onOpenApp() devolve false",
            src.contains("if (!launched)") && src.contains("collapsedFocusRequester.requestFocusAfterDismiss()"),
        )
    }
}
