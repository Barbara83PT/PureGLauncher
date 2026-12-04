package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contraste do MONOCHROME_ADAPTIVE em Modo Dia alinhado com `glass-lab.html`:
 * - Scrim de Dia subtil (sem lavar o wallpaper a branco);
 * - Cartões e prateleira de vidro fosco claro com texto antracite `#181818` de alto contraste.
 */
class MonochromeDayContrastTest {

    private val day = resolveLiquidGlassPalette(
        variant = LiquidGlassVariant.MONOCHROME_ADAPTIVE,
        period = DayPeriod.DAY,
    )

    @Test
    fun `scrim de dia e subtil e nao lava o wallpaper fotografico`() {
        val glassDay = resolveGlassPalette(LiquidGlassVariant.MONOCHROME_ADAPTIVE, DayPeriod.DAY)
        assertTrue(
            "scrim diurno deve permanecer subtil (<= 0.10): ${glassDay.scrimOverlay.alpha}",
            glassDay.scrimOverlay.alpha <= 0.10f,
        )
        assertEquals(Color.White, day.onWallpaper)
    }

    @Test
    fun `texto sobre vidro claro cumpre wcag no cartao e na prateleira`() {
        val card = day.cardGlass.compositeOver(Color.White)
        assertTrue(contrastRatio(day.onGlass, card) >= 7.0f)
        assertTrue(contrastRatio(day.onGlassSecondary, card) >= 4.5f)
        val shelf = day.shelfContainer.compositeOver(Color(0xFF1A1A1A))
        assertTrue(contrastRatio(day.onGlass, shelf) >= 4.5f)
    }

    @Test
    fun `rotulos de apps focados de dia usam antracite e nao branco`() {
        assertTrue(MONOCHROME_DAY_FOCUSED_LABEL.relativeLuma() < 0.2f)
        val shelf = day.shelfContainer.compositeOver(Color.White)
        assertTrue(contrastRatio(MONOCHROME_DAY_FOCUSED_LABEL, shelf) >= 4.5f)
    }

    @Test
    fun `acentos informativos sao monocromaticos no modo dia`() {
        assertEquals(day.tertiary, day.tertiary)
        assertTrue("terciário diurno devia ser escuro", day.tertiary.relativeLuma() < 0.4f)
        assertTrue(day.primaryContainer.alpha < 0.2f)
    }
}

private val MONOCHROME_DAY_FOCUSED_LABEL = Color(0xFF181818)

private fun Color.relativeLuma(): Float {
    fun linear(c: Float): Float =
        if (c <= 0.03928f) c / 12.92f else Math.pow(((c + 0.055) / 1.055), 2.4).toFloat()
    return 0.2126f * linear(red) + 0.7152f * linear(green) + 0.0722f * linear(blue)
}

private fun Color.compositeOver(background: Color): Color = Color(
    red = red * alpha + background.red * (1f - alpha),
    green = green * alpha + background.green * (1f - alpha),
    blue = blue * alpha + background.blue * (1f - alpha),
    alpha = 1f,
)

private fun contrastRatio(first: Color, second: Color): Float {
    val l1 = first.relativeLuma()
    val l2 = second.relativeLuma()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}
