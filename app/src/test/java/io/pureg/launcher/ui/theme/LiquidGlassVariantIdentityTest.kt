package io.pureg.launcher.ui.theme

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Identidade das 3 variantes do PureG Glass e retrocompatibilidade das chaves de DataStore.
 *
 * Os nomes visíveis mudaram (Monocromo / Cristal / Prisma) mas as chaves guardadas
 * (`MONOCHROME_ADAPTIVE` / `CLEAR_GLASS` / `OBSIDIAN_ORIGINAL`) têm de continuar a
 * resolver, para não perder as preferências dos utilizadores existentes.
 */
class LiquidGlassVariantIdentityTest {

    private val day: (LiquidGlassVariant) -> LiquidGlassPalette = { variant ->
        resolveLiquidGlassPalette(variant, DayPeriod.DAY)
    }
    private val night: (LiquidGlassVariant) -> LiquidGlassPalette = { variant ->
        resolveLiquidGlassPalette(variant, DayPeriod.NIGHT)
    }

    @Test
    fun `chaves de DataStore mantem-se inalteradas`() {
        // Retrocompatibilidade: os storedValue NÃO acompanham os novos nomes visíveis.
        assertEquals("MONOCHROME_ADAPTIVE", LiquidGlassVariant.MONOCHROME_ADAPTIVE.storedValue)
        assertEquals("CLEAR_GLASS", LiquidGlassVariant.CLEAR_GLASS.storedValue)
        assertEquals("OBSIDIAN_ORIGINAL", LiquidGlassVariant.OBSIDIAN_ORIGINAL.storedValue)
    }

    @Test
    fun `fromStored resolve as tres chaves antigas`() {
        assertEquals(
            LiquidGlassVariant.MONOCHROME_ADAPTIVE,
            LiquidGlassVariant.fromStored("MONOCHROME_ADAPTIVE"),
        )
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("CLEAR_GLASS"))
        assertEquals(
            LiquidGlassVariant.OBSIDIAN_ORIGINAL,
            LiquidGlassVariant.fromStored("OBSIDIAN_ORIGINAL"),
        )
        // Valores desconhecidos/nulos continuam a cair no Mono (nunca lança).
        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, LiquidGlassVariant.fromStored(null))
        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, LiquidGlassVariant.fromStored("???"))
    }

    @Test
    fun `temas guardados em DataStore mantem compatibilidade`() {
        assertEquals(MenuThemeMode.GOOGLE_TV, MenuThemeMode.fromStored("GOOGLE_TV"))
        assertEquals(MenuThemeMode.LIQUID_GLASS, MenuThemeMode.fromStored("LIQUID_GLASS"))
        assertEquals(MenuThemeMode.NOTHING_OS, MenuThemeMode.fromStored("NOTHING_OS"))
        // caixa indiferente
        assertEquals(MenuThemeMode.LIQUID_GLASS, MenuThemeMode.fromStored("liquid_glass"))
    }

    @Test
    fun `monocromo mantem a estetica preto e branco adaptativa`() {
        val mono = day(LiquidGlassVariant.MONOCHROME_ADAPTIVE)
        assertTrue("vidro claro de dia", mono.panelGlass.relativeLuma() > 0.7f)
        assertTrue("texto antracite de dia", mono.onGlass.relativeLuma() < 0.2f)
        val monoNight = night(LiquidGlassVariant.MONOCHROME_ADAPTIVE)
        assertTrue("vidro escuro de noite", monoNight.panelGlass.relativeLuma() < 0.2f)
        assertTrue("texto branco de noite", monoNight.onGlass.relativeLuma() > 0.9f)
    }

    @Test
    fun `cristal e totalmente transparente e vidrado`() {
        val cristal = day(LiquidGlassVariant.CLEAR_GLASS)
        val cristalNight = night(LiquidGlassVariant.CLEAR_GLASS)
        // Alta transparência: painéis deixam passar o wallpaper.
        assertTrue("painel Cristal dia translúcido", cristal.panelGlass.alpha in 0.6f..0.72f)
        assertTrue("painel Cristal noite translúcido", cristalNight.panelGlass.alpha in 0.5f..0.65f)
        // Cartões quase transparentes.
        assertTrue(cristal.cardGlass.alpha < 0.2f)
        // Reflexo especular fino: borda forte mais luminosa que a subtil.
        assertTrue(cristal.borderStrong.relativeLuma() >= cristal.borderSubtle.relativeLuma())
        // Legibilidade WCAG do texto branco sobre o painel composto com um céu claro.
        // Pior caso: céu branco puro por trás do painel de vidro (sem scrim).
        val composite = compositeOverCustom(
            cristal.panelGlass,
            cristal.panelGlass.alpha,
            androidx.compose.ui.graphics.Color.White,
        )
        val ratio = contrastRatio(cristal.onGlass, composite)
        assertTrue("texto Cristal em Dia com contraste $ratio", ratio >= 4.5f)

        // E também sobre o pior caso do véu (a paisagem escura em Noite).
        val nightComposite = cristalNight.panelGlass.compositeOver(androidx.compose.ui.graphics.Color(0xFF202830))
        assertTrue(
            "texto Cristal em Noite com contraste ${contrastRatio(cristalNight.onGlass, nightComposite)}",
            contrastRatio(cristalNight.onGlass, nightComposite) >= 4.5f,
        )
    }

    @Test
    fun `prisma funde a base escura com acentos PureG`() {
        val prisma = day(LiquidGlassVariant.OBSIDIAN_ORIGINAL)
        // Base escura elegante.
        assertTrue("base Prisma escura", prisma.panelGlass.relativeLuma() < 0.06f)
        assertTrue("vidro Prisma translúcido", prisma.panelGlass.alpha in 0.85f..0.93f)
        // Prisma de assinatura: azul, violeta, rosa, coral, ciano.
        assertEquals(5, prisma.accentSequence.size)
        assertTrue(prisma.accentSequence.any { it.blue > 0.6f && it.red < 0.4f }) // azul PureG
        assertTrue(prisma.accentSequence.any { it.red > 0.8f && it.blue > 0.4f })  // rosa PureG
        // Bordas luminosas com tinta PureG.
        assertTrue(prisma.borderSelected.relativeLuma() > 0.4f)
        // Mantém as cores originais dos ícones (sem filtro monocromático).
        assertFalse(
            io.pureg.launcher.feature.apps.MonochromeIconTransform.isMonochromeApplied(
                LiquidGlassVariant.OBSIDIAN_ORIGINAL,
            ),
        )
    }

    @Test
    fun `as tres variantes sao visualmente distintas entre si`() {
        val mono = day(LiquidGlassVariant.MONOCHROME_ADAPTIVE)
        val cristal = day(LiquidGlassVariant.CLEAR_GLASS)
        val prisma = day(LiquidGlassVariant.OBSIDIAN_ORIGINAL)
        assertNotEquals(mono.panelGlass, cristal.panelGlass)
        assertNotEquals(cristal.panelGlass, prisma.panelGlass)
        assertNotEquals(mono.accentSequence, prisma.accentSequence)
    }
}

private fun androidx.compose.ui.graphics.Color.relativeLuma(): Float =
    0.299f * red + 0.587f * green + 0.114f * blue

/**
 * Compõe este color (com o seu alpha) sobre [background] opaco.
 * `this` é o vidro translúcido; [background] é o que está por trás (céu/paisagem).
 */
private fun androidx.compose.ui.graphics.Color.compositeOver(
    background: androidx.compose.ui.graphics.Color,
): androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(
    red = red * alpha + background.red * (1f - alpha),
    green = green * alpha + background.green * (1f - alpha),
    blue = blue * alpha + background.blue * (1f - alpha),
    alpha = 1f,
)

/** Versão com parâmetros explícitos para composição invertida nos testes. */
private fun compositeOverCustom(
    fg: androidx.compose.ui.graphics.Color,
    fgAlpha: Float,
    bg: androidx.compose.ui.graphics.Color,
): androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(
    red = fg.red * fgAlpha + bg.red * (1f - fgAlpha),
    green = fg.green * fgAlpha + bg.green * (1f - fgAlpha),
    blue = fg.blue * fgAlpha + bg.blue * (1f - fgAlpha),
    alpha = 1f,
)

/** Rácio de contraste WCAG 2.x com luminância linearizada (sRGB → linear). */
private fun contrastRatio(
    a: androidx.compose.ui.graphics.Color,
    b: androidx.compose.ui.graphics.Color,
): Float {
    fun lin(c: Float): Float = if (c <= 0.04045f) {
        c / 12.92f
    } else {
        Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    }
    fun lum(color: androidx.compose.ui.graphics.Color): Float =
        0.2126f * lin(color.red) + 0.7152f * lin(color.green) + 0.0722f * lin(color.blue)
    val la = lum(a)
    val lb = lum(b)
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

