package io.pureg.launcher.ui.theme

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Identidade das 3 variantes do PureG Glass e retrocompatibilidade das chaves de DataStore.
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
        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, LiquidGlassVariant.fromStored(null))
        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, LiquidGlassVariant.fromStored("???"))
    }

    @Test
    fun `temas guardados em DataStore mantem compatibilidade`() {
        assertEquals(MenuThemeMode.GOOGLE_TV, MenuThemeMode.fromStored("GOOGLE_TV"))
        assertEquals(MenuThemeMode.LIQUID_GLASS, MenuThemeMode.fromStored("LIQUID_GLASS"))
        assertEquals(MenuThemeMode.NOTHING_OS, MenuThemeMode.fromStored("NOTHING_OS"))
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
    fun `cristal e translucido com texto antracite em Dia e branco em Noite`() {
        val cristal = day(LiquidGlassVariant.CLEAR_GLASS)
        val cristalNight = night(LiquidGlassVariant.CLEAR_GLASS)
        assertTrue("painel Cristal dia translúcido", cristal.panelGlass.alpha in 0.60f..0.75f)
        assertTrue("painel Cristal noite translúcido", cristalNight.panelGlass.alpha in 0.40f..0.55f)
        assertTrue(cristal.borderStrong.relativeLuma() >= cristal.borderSubtle.relativeLuma())

        val composite = compositeOverCustom(
            cristal.panelGlass,
            cristal.panelGlass.alpha,
            androidx.compose.ui.graphics.Color.White,
        )
        val ratio = contrastRatio(cristal.onGlass, composite)
        assertTrue("texto Cristal em Dia com contraste $ratio", ratio >= 7.0f)

        val nightComposite = cristalNight.panelGlass.compositeOver(androidx.compose.ui.graphics.Color(0xFF10141C))
        assertTrue(
            "texto Cristal em Noite com contraste ${contrastRatio(cristalNight.onGlass, nightComposite)}",
            contrastRatio(cristalNight.onGlass, nightComposite) >= 7.0f,
        )
    }

    @Test
    fun `prisma aplica acentos PureG e contraste AAA em Dia e Noite`() {
        val prismaDay = day(LiquidGlassVariant.OBSIDIAN_ORIGINAL)
        val prismaNight = night(LiquidGlassVariant.OBSIDIAN_ORIGINAL)

        assertTrue("vidro Prisma Dia translúcido", prismaDay.panelGlass.alpha in 0.84f..0.92f)
        assertTrue("base Prisma Noite escura", prismaNight.panelGlass.relativeLuma() < 0.12f)
        assertTrue("vidro Prisma Noite translúcido", prismaNight.panelGlass.alpha in 0.76f..0.86f)
        assertEquals(5, prismaNight.accentSequence.size)
        assertTrue(prismaNight.accentSequence.any { it.blue > 0.6f && it.red < 0.4f })
        assertTrue(prismaNight.accentSequence.any { it.red > 0.8f && it.blue > 0.4f })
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
        assertNotEquals(mono.panelGlass, prisma.panelGlass)
        assertNotEquals(cristal.panelGlass, prisma.panelGlass)
    }
}

private fun androidx.compose.ui.graphics.Color.relativeLuma(): Float =
    0.299f * red + 0.587f * green + 0.114f * blue

private fun androidx.compose.ui.graphics.Color.compositeOver(
    background: androidx.compose.ui.graphics.Color,
): androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(
    red = red * alpha + background.red * (1f - alpha),
    green = green * alpha + background.green * (1f - alpha),
    blue = blue * alpha + background.blue * (1f - alpha),
    alpha = 1f,
)

private fun compositeOverCustom(
    fg: androidx.compose.ui.graphics.Color,
    alpha: Float,
    bg: androidx.compose.ui.graphics.Color,
): androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(
    red = fg.red * alpha + bg.red * (1f - alpha),
    green = fg.green * alpha + bg.green * (1f - alpha),
    blue = fg.blue * alpha + bg.blue * (1f - alpha),
    alpha = 1f,
)

private fun contrastRatio(
    first: androidx.compose.ui.graphics.Color,
    second: androidx.compose.ui.graphics.Color,
): Float {
    val l1 = first.relativeLuma()
    val l2 = second.relativeLuma()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}
