package io.pureg.launcher.feature.apps

import io.pureg.launcher.ui.theme.LiquidGlassVariant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MonochromeIconFilterTest {

    @Before
    fun setUp() {
        MonochromeIconCache.clear()
    }

    @After
    fun tearDown() {
        MonochromeIconCache.clear()
    }

    // ---------------------------------------------------------------- classificador

    @Test
    fun `bordas brancas classificam como fundo claro`() {
        val edges = IntArray(64) { argb(alpha = 255, r = 255, g = 255, b = 255) }
        assertEquals(MonochromeTreatment.LIGHT_BACKGROUND, MonochromeEdgeClassifier.classify(edges))
    }

    @Test
    fun `bordas pretas classificam como escuras ou saturadas`() {
        val edges = IntArray(64) { argb(alpha = 255, r = 17, g = 17, b = 17) }
        assertEquals(MonochromeTreatment.DARK_OR_SATURATED, MonochromeEdgeClassifier.classify(edges))
    }

    @Test
    fun `bordas cinzentas claras dessaturadas sao fundo claro`() {
        val edges = IntArray(64) { argb(alpha = 255, r = 234, g = 234, b = 234) }
        assertEquals(MonochromeTreatment.LIGHT_BACKGROUND, MonochromeEdgeClassifier.classify(edges))
    }

    @Test
    fun `bordas de cor escura e saturada classificam como escuras ou saturadas`() {
        // Laranja saturado escuro: luminância ~0,55 (< limiar) → inversão.
        val edges = IntArray(64) { argb(alpha = 255, r = 255, g = 128, b = 0) }
        assertEquals(MonochromeTreatment.DARK_OR_SATURATED, MonochromeEdgeClassifier.classify(edges))
    }

    @Test
    fun `bordas claras saturadas mantem fundo claro (ciano tipo TizenTube)`() {
        // Ciano claro saturado (TizenTube): inverter daria fundo escuro — deve DESSATURAR.
        val edges = IntArray(64) { argb(alpha = 255, r = 128, g = 219, b = 255) }
        assertEquals(MonochromeTreatment.LIGHT_BACKGROUND, MonochromeEdgeClassifier.classify(edges))
    }

    @Test
    fun `bordas amarelas claras saturadas mantem fundo claro`() {
        // Amarelo saturado: luminância ~0,85 e saturação 0,6 — inverter daria fundo azulado.
        val edges = IntArray(64) { argb(alpha = 255, r = 255, g = 224, b = 102) }
        assertEquals(MonochromeTreatment.LIGHT_BACKGROUND, MonochromeEdgeClassifier.classify(edges))
    }

    @Test
    fun `bordas totalmente transparentes classificam como glifo monocromatico escuro`() {
        // Ícone sem banner 16:9 (Definições, Galeria, Porta 5555): sem bordas opacas o glifo
        // passa a silhueta antracite sobre o tile branco uniforme.
        val edges = IntArray(64) { argb(alpha = 0, r = 0, g = 0, b = 0) }
        assertEquals(MonochromeTreatment.INK_ON_LIGHT_TILE, MonochromeEdgeClassifier.classify(edges))
    }

    @Test
    fun `bordas maioritariamente transparentes classificam como glifo monocromatico escuro`() {
        // 16 de 64 amostras opacas (25% < 35%): o conteúdo é um glifo solto, não um banner.
        val edges = IntArray(64) { index ->
            if (index < 16) {
                argb(alpha = 255, r = 255, g = 255, b = 255)
            } else {
                argb(alpha = 0, r = 0, g = 0, b = 0)
            }
        }
        assertEquals(MonochromeTreatment.INK_ON_LIGHT_TILE, MonochromeEdgeClassifier.classify(edges))
    }

    @Test
    fun `amostra vazia assume glifo monocromatico escuro`() {
        assertEquals(MonochromeTreatment.INK_ON_LIGHT_TILE, MonochromeEdgeClassifier.classify(IntArray(0)))
    }

    @Test
    fun `glifo monocromatico usa antracite 181818 preservando alpha`() {
        val out = MonochromeIconTransform.mapPixel(
            argb(alpha = 200, r = 12, g = 240, b = 90),
            MonochromeTreatment.INK_ON_LIGHT_TILE,
        )
        assertEquals(200, (out ushr 24) and 0xFF)
        assertEquals(0x18, (out ushr 16) and 0xFF)
        assertEquals(0x18, (out ushr 8) and 0xFF)
        assertEquals(0x18, out and 0xFF)
        assertEquals(MONOCHROME_INK_ARGB and 0x00FFFFFF, out and 0x00FFFFFF)
    }

    @Test
    fun `bordas mistas decidem pela media`() {
        // Metade branca + metade preta: média de luminância ~0,5 (< limiar) → inversão.
        val edges = IntArray(64) { index ->
            if (index < 32) {
                argb(alpha = 255, r = 255, g = 255, b = 255)
            } else {
                argb(alpha = 255, r = 17, g = 17, b = 17)
            }
        }
        assertEquals(MonochromeTreatment.DARK_OR_SATURATED, MonochromeEdgeClassifier.classify(edges))
    }

    // --------------------------------------------------------- mapeador por pixel

    @Test
    fun `fundo claro mantem o branco e escurece o logotipo`() {
        val white = MonochromeIconTransform.mapPixel(
            argb(alpha = 255, r = 255, g = 255, b = 255),
            MonochromeTreatment.LIGHT_BACKGROUND,
        )
        val darkLogo = MonochromeIconTransform.mapPixel(
            argb(alpha = 255, r = 38, g = 38, b = 38),
            MonochromeTreatment.LIGHT_BACKGROUND,
        )
        assertTrue("branco devia manter-se branco: $white", channelOf(white) >= 250)
        assertTrue("logótipo escuro devia ficar quase preto: $darkLogo", channelOf(darkLogo) <= 51)
    }

    @Test
    fun `inversao transforma fundo escuro em branco e logotipo claro em preto`() {
        val darkBackground = MonochromeIconTransform.mapPixel(
            argb(alpha = 255, r = 17, g = 17, b = 17),
            MonochromeTreatment.DARK_OR_SATURATED,
        )
        val lightLogo = MonochromeIconTransform.mapPixel(
            argb(alpha = 255, r = 242, g = 242, b = 242),
            MonochromeTreatment.DARK_OR_SATURATED,
        )
        assertTrue("fundo escuro devia ficar branco: $darkBackground", channelOf(darkBackground) >= 242)
        assertTrue("logótipo claro devia ficar preto: $lightLogo", channelOf(lightLogo) <= 13)
    }

    @Test
    fun `saida e monocromatica estrita (R = G = B) para qualquer entrada`() {
        listOf(
            Triple(255, 0, 0),
            Triple(0, 255, 0),
            Triple(0, 0, 255),
            Triple(255, 224, 102),
            Triple(17, 34, 51),
        ).forEach { (r, g, b) ->
            listOf(
                MonochromeTreatment.LIGHT_BACKGROUND,
                MonochromeTreatment.DARK_OR_SATURATED,
            ).forEach { treatment ->
                val out = MonochromeIconTransform.mapPixel(argb(alpha = 255, r = r, g = g, b = b), treatment)
                assertEquals("canal R devia igualar G em ($r,$g,$b)", channelOf(out), ((out ushr 8) and 0xFF))
                assertEquals("canal G devia igualar B em ($r,$g,$b)", ((out ushr 8) and 0xFF), (out and 0xFF))
            }
        }
    }

    @Test
    fun `alpha e preservado pelo mapeador`() {
        val out = MonochromeIconTransform.mapPixel(
            argb(alpha = 180, r = 120, g = 30, b = 200),
            MonochromeTreatment.LIGHT_BACKGROUND,
        )
        assertEquals(180, (out ushr 24) and 0xFF)
    }

    @Test
    fun `pixel totalmente transparente fica inalterado`() {
        val input = argb(alpha = 0, r = 120, g = 30, b = 200)
        assertEquals(input, MonochromeIconTransform.mapPixel(input, MonochromeTreatment.LIGHT_BACKGROUND))
    }

    @Test
    fun `os dois tratamentos produzem resultados distintos`() {
        val input = argb(alpha = 255, r = 120, g = 120, b = 120)
        val light = MonochromeIconTransform.mapPixel(input, MonochromeTreatment.LIGHT_BACKGROUND)
        val dark = MonochromeIconTransform.mapPixel(input, MonochromeTreatment.DARK_OR_SATURATED)
        assertNotEquals(channelOf(light), channelOf(dark))
    }

    // ------------------------------------------------------------- gating variante

    @Test
    fun `obsidian original nao recebe tratamento (cores originais)`() {
        assertFalse(MonochromeIconTransform.isMonochromeApplied(LiquidGlassVariant.OBSIDIAN_ORIGINAL))
    }

    @Test
    fun `clear glass e variante nula nao recebem tratamento`() {
        assertFalse(MonochromeIconTransform.isMonochromeApplied(LiquidGlassVariant.CLEAR_GLASS))
        assertFalse(MonochromeIconTransform.isMonochromeApplied(null))
    }

    @Test
    fun `monochrome adaptive recebe tratamento`() {
        assertTrue(MonochromeIconTransform.isMonochromeApplied(LiquidGlassVariant.MONOCHROME_ADAPTIVE))
    }

    // ----------------------------------------------------------------------- cache

    @Test
    fun `cache grava por pacote e separa banner de icone`() {
        MonochromeIconCache.record("com.app.exemplo", preferBanner = true, MonochromeTreatment.LIGHT_BACKGROUND)
        assertEquals(
            MonochromeTreatment.LIGHT_BACKGROUND,
            MonochromeIconCache.get("com.app.exemplo", preferBanner = true),
        )
        assertNull(MonochromeIconCache.get("com.app.exemplo", preferBanner = false))
        assertNull(MonochromeIconCache.get("com.outra.app", preferBanner = true))
    }

    @Test
    fun `pacote em branco nunca fica em cache`() {
        MonochromeIconCache.record("", preferBanner = true, MonochromeTreatment.DARK_OR_SATURATED)
        assertNull(MonochromeIconCache.get("", preferBanner = true))
    }

    // --------------------------------------------------------------------- helpers

    private fun argb(alpha: Int, r: Int, g: Int, b: Int): Int =
        (alpha shl 24) or (r shl 16) or (g shl 8) or b

    private fun channelOf(argb: Int): Int = (argb ushr 16) and 0xFF
}
