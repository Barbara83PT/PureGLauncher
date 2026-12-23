package io.pureg.launcher.ui.theme

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Identidade única do PureG Glass (Cristal) e migração segura de chaves legadas de DataStore.
 */
class LiquidGlassVariantIdentityTest {

    @Test
    fun `chave de DataStore de Cristal mantem-se inalterada`() {
        assertEquals("CLEAR_GLASS", LiquidGlassVariant.CLEAR_GLASS.storedValue)
    }

    @Test
    fun `fromStored migra todas as chaves antigas para CLEAR_GLASS sem erro`() {
        listOf(
            "MONOCHROME_ADAPTIVE",
            "CLEAR_GLASS",
            "OBSIDIAN_ORIGINAL",
            "MONOCROMO",
            "PRISMA",
            "monochrome",
            "prism",
            "",
            null,
            "???",
        ).forEach { legacy ->
            assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored(legacy))
        }
    }

    @Test
    fun `temas guardados em DataStore mantem compatibilidade`() {
        assertEquals(MenuThemeMode.GOOGLE_TV, MenuThemeMode.fromStored("GOOGLE_TV"))
        assertEquals(MenuThemeMode.LIQUID_GLASS, MenuThemeMode.fromStored("LIQUID_GLASS"))
        assertEquals(MenuThemeMode.NOTHING_OS, MenuThemeMode.fromStored("NOTHING_OS"))
        assertEquals(MenuThemeMode.LIQUID_GLASS, MenuThemeMode.fromStored("liquid_glass"))
    }

    @Test
    fun `cristal e translucido com texto antracite em Dia e branco em Noite`() {
        val cristal = resolveLiquidGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.DAY)
        val cristalNight = resolveLiquidGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.NIGHT)
        assertTrue("painel Cristal dia translúcido", cristal.panelGlass.alpha in 0.60f..0.75f)
        assertTrue("painel Cristal noite translúcido (WCAG AA)", cristalNight.panelGlass.alpha in 0.68f..0.82f)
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
}

private fun androidx.compose.ui.graphics.Color.relativeLuma(): Float {
    fun linear(c: Float): Float =
        if (c <= 0.03928f) c / 12.92f else Math.pow(((c + 0.055) / 1.055), 2.4).toFloat()
    return 0.2126f * linear(red) + 0.7152f * linear(green) + 0.0722f * linear(blue)
}

private fun androidx.compose.ui.graphics.Color.compositeOver(
    background: androidx.compose.ui.graphics.Color,
): androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(
    red = red * alpha + background.red * (1f - alpha),
    green = green * alpha + background.green * (1f - alpha),
    blue = blue * alpha + background.blue * (1f - alpha),
    alpha = 1f,
)

private fun compositeOverCustom(
    foreground: androidx.compose.ui.graphics.Color,
    alpha: Float,
    background: androidx.compose.ui.graphics.Color,
): androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(
    red = foreground.red * alpha + background.red * (1f - alpha),
    green = foreground.green * alpha + background.green * (1f - alpha),
    blue = foreground.blue * alpha + background.blue * (1f - alpha),
    alpha = 1f,
)

private fun contrastRatio(
    foreground: androidx.compose.ui.graphics.Color,
    background: androidx.compose.ui.graphics.Color,
): Float {
    val l1 = foreground.relativeLuma()
    val l2 = background.relativeLuma()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}
