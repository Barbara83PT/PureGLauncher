package io.pureg.launcher.feature.apps

import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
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
        val edges = IntArray(64) { argb(alpha = 255, r = 255, g = 224, b = 102) }
        assertEquals(MonochromeTreatment.LIGHT_BACKGROUND, MonochromeEdgeClassifier.classify(edges))
    }

    @Test
    fun `bordas mistas decidem pela media`() {
        val edges = IntArray(64) { index ->
            if (index < 32) {
                argb(alpha = 255, r = 255, g = 255, b = 255)
            } else {
                argb(alpha = 255, r = 17, g = 17, b = 17)
            }
        }
        assertEquals(MonochromeTreatment.DARK_OR_SATURATED, MonochromeEdgeClassifier.classify(edges))
    }

    @Test
    fun `icones opacos NUNCA colapsam numa cor plana`() {
        // Regressão dos retângulos pretos (#181818 sólido em DIGI TV/TizenTube/Nuvio/Porta 5555):
        // um ícone opaco tem de produzir uma matriz que preserve a variação de luminância.
        val amostras = listOf(
            "DIGI TV" to argb(alpha = 255, r = 30, g = 60, b = 170),
            "TizenTube" to argb(alpha = 255, r = 128, g = 219, b = 255),
            "Nuvio" to argb(alpha = 255, r = 20, g = 20, b = 20),
            "Porta 5555" to argb(alpha = 255, r = 220, g = 30, b = 30),
        )
        amostras.forEach { (nome, pixel) ->
            val treatment = MonochromeEdgeClassifier.classify(IntArray(64) { pixel })
            val out = MonochromeIconTransform.mapPixel(pixel, treatment)
            val channel = channelOf(out)
            assertEquals("$nome perdeu alpha", 255, (out ushr 24) and 0xFF)
            assertTrue("$nome devia cumprir R=G=B", channel == ((out ushr 8) and 0xFF))
            // O resultado não pode ser a tinta plana #181818 quando a entrada não é escura.
            val entradaEscura = ((pixel ushr 16) and 0xFF) <= 0x20
            if (!entradaEscura) {
                assertNotEquals(
                    "$nome colapsou em #181818 (cor plana)",
                    0x18,
                    channel,
                )
            }
        }

        // Um fundo claro e um escuro têm de produzir resultados distintos (curva não constante).
        // Nota: o escuro é invertido para branco por desenho (DARK_OR_SATURATED), por isso
        // comparamos com um tom intermédio, não com o branco.
        val claro = MonochromeIconTransform.mapPixel(
            argb(255, 250, 250, 250),
            MonochromeTreatment.LIGHT_BACKGROUND,
        )
        val escuro = MonochromeIconTransform.mapPixel(
            argb(255, 12, 12, 12),
            MonochromeTreatment.DARK_OR_SATURATED,
        )
        val medio = MonochromeIconTransform.mapPixel(
            argb(255, 0x68, 0x68, 0x68),
            MonochromeTreatment.LIGHT_BACKGROUND,
        )
        assertTrue("fundo claro devia ficar branco", channelOf(claro) >= 240)
        assertTrue("fundo escuro devia ficar claro após inversão", channelOf(escuro) >= 200)
        assertEquals("tom intermédio devia ficar antracite", 0x18, channelOf(medio))
    }

    @Test
    fun `amostra vazia devolve fundo claro por omissao`() {
        assertEquals(MonochromeTreatment.LIGHT_BACKGROUND, MonochromeEdgeClassifier.classify(IntArray(0)))
    }

    @Test
    fun `bordas totalmente transparentes devolvem fundo claro (nunca tinta plana)`() {
        val edges = IntArray(64) { argb(alpha = 0, r = 0, g = 0, b = 0) }
        assertEquals(MonochromeTreatment.LIGHT_BACKGROUND, MonochromeEdgeClassifier.classify(edges))
    }

    @Test
    fun `bordas maioritariamente transparentes devolvem fundo claro (nunca tinta plana)`() {
        val edges = IntArray(64) { index ->
            if (index < 16) argb(255, 255, 255, 255) else argb(0, 0, 0, 0)
        }
        assertEquals(MonochromeTreatment.LIGHT_BACKGROUND, MonochromeEdgeClassifier.classify(edges))
    }

    // --------------------------------------------------------- curva de contraste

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
    fun `tons intermédios (Galeria 3_68 para 1) passam a contraste WCAG AA`() {
        // Cinzento médio #686868 sobre cartão #F2F2F2 dava 3,68:1 (falha AA).
        val mid = argb(alpha = 255, r = 0x68, g = 0x68, b = 0x68)
        val out = MonochromeIconTransform.mapPixel(mid, MonochromeTreatment.LIGHT_BACKGROUND)
        val channel = channelOf(out)
        val cardLuma = relativeLuma(0xF2, 0xF2, 0xF2)
        val outLuma = relativeLuma(channel, channel, channel)
        val ratio = contrastRatio(outLuma, cardLuma)
        assertTrue("tom intermédio com contraste $ratio (canal ${channel.toString(16)})", ratio >= 4.5f)
        assertTrue(
            "canal ${channel.toString(16)} devia ficar entre #181818 e #2A2A2A",
            channel in 0x18..0x2A,
        )
    }

    @Test
    fun `taxa de contraste do badge Telemovel cumpre WCAG AAA`() {
        val fg = MONOCHROME_INK_ARGB
        val bg = 0xFFFFFFFF.toInt()
        val ratio = contrastRatio(
            relativeLuma((fg ushr 16) and 0xFF, (fg ushr 8) and 0xFF, fg and 0xFF),
            relativeLuma((bg ushr 16) and 0xFF, (bg ushr 8) and 0xFF, bg and 0xFF),
        )
        assertTrue("badge Telemóvel com contraste $ratio", ratio >= 7f)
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

    // ------------------------------------------------------------- gating por tema

    @Test
    fun `obsidian original, tv material e nothing os nunca aplicam filtro`() {
        assertFalse(
            MonochromeIconTransform.shouldApplyFilter(
                MenuThemeMode.LIQUID_GLASS,
                LiquidGlassVariant.OBSIDIAN_ORIGINAL,
            ),
        )
        assertFalse(
            MonochromeIconTransform.shouldApplyFilter(
                MenuThemeMode.GOOGLE_TV,
                LiquidGlassVariant.MONOCHROME_ADAPTIVE,
            ),
        )
        assertFalse(
            MonochromeIconTransform.shouldApplyFilter(
                MenuThemeMode.NOTHING_OS,
                LiquidGlassVariant.MONOCHROME_ADAPTIVE,
            ),
        )
        assertFalse(MonochromeIconTransform.isMonochromeApplied(LiquidGlassVariant.CLEAR_GLASS))
        assertFalse(MonochromeIconTransform.isMonochromeApplied(null))
    }

    @Test
    fun `monochrome adaptive em liquid glass aplica filtro`() {
        assertTrue(
            MonochromeIconTransform.shouldApplyFilter(
                MenuThemeMode.LIQUID_GLASS,
                LiquidGlassVariant.MONOCHROME_ADAPTIVE,
            ),
        )
    }

    // ------------------------------------------------------- chave de cache do Coil

    @Test
    fun `chave de cache nunca contem sufixo mono e invalida as antigas`() {
        val keyMono = AppIconCacheKey.build(
            packageName = "com.digi.tv",
            activityName = "",
            preferBanner = true,
            padNonAdaptiveIcon = false,
            targetWidthPx = 320,
            targetHeightPx = 180,
            preferRgb565 = true,
        )
        assertFalse("chave não pode terminar em _mono", keyMono.endsWith("_mono"))
        assertTrue("chave deve usar o prefixo versionado v2", keyMono.startsWith("app_v2_"))
        assertTrue(AppIconCacheKey.isLegacyMonochromeKey("app_com.x_._banner_320x180_565_mono"))
        assertFalse(AppIconCacheKey.isLegacyMonochromeKey(keyMono))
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

    /** Luminância relativa WCAG (sRGB linearizada). */
    private fun relativeLuma(r: Int, g: Int, b: Int): Float {
        fun lin(c: Int): Float {
            val v = c / 255f
            return if (v <= 0.04045f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4)
                .toFloat()
        }
        return 0.2126f * lin(r) + 0.7152f * lin(g) + 0.0722f * lin(b)
    }

    private fun contrastRatio(a: Float, b: Float): Float {
        val hi = maxOf(a, b)
        val lo = minOf(a, b)
        return (hi + 0.05f) / (lo + 0.05f)
    }
}
