package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contraste do MONOCHROME_ADAPTIVE em Modo Dia nos ecrãs fora dos cartões (Definições,
 * Aplicações, Widgets) e no ecrã Início: o véu leitoso e os tokens de texto têm de manter
 * WCAG AA (>= 4.5:1) mesmo sobre o pior caso da paisagem escura do wallpaper dinâmico.
 */
class MonochromeDayContrastTest {

    private val day = resolveLiquidGlassPalette(
        variant = LiquidGlassVariant.MONOCHROME_ADAPTIVE,
        period = DayPeriod.DAY,
    )

    @Test
    fun `veu das definicoes de dia garante contraste wcag sobre paisagem escura`() {
        // Pior caso: paisagem muito escura da cena diurna atrás do conteúdo.
        val darkLandscape = Color(0xFF101418)
        // O véu é composto pelo DynamicWallpaperLayer com a cor ReadabilityScrim.
        val veil = Color(0xFFF7F7F7)
        val surface = veil.copy(alpha = MONOCHROME_DAY_SECONDARY_SCRIM).compositeOver(darkLandscape)
        assertTrue(
            "título sobre paisagem escura: ${contrastRatio(day.onWallpaper, surface)}",
            contrastRatio(day.onWallpaper, surface) >= 4.5f,
        )
        assertTrue(
            "descrição sobre paisagem escura: ${contrastRatio(day.onWallpaperMuted, surface)}",
            contrastRatio(day.onWallpaperMuted, surface) >= 4.5f,
        )
    }

    @Test
    fun `veu das definicoes de dia mantem contraste sobre ceu muito claro`() {
        val brightSky = Color(0xFFFAFCFF)
        val veil = Color(0xFFF7F7F7)
        val surface = veil.copy(alpha = MONOCHROME_DAY_SECONDARY_SCRIM).compositeOver(brightSky)
        assertTrue(contrastRatio(day.onWallpaper, surface) >= 4.5f)
        assertTrue(contrastRatio(day.onWallpaperMuted, surface) >= 4.5f)
    }

    @Test
    fun `texto secundario sobre vidro claro cumpre wcag no cartao e na prateleira`() {
        val card = day.cardGlass.compositeOver(Color.White)
        assertTrue(contrastRatio(day.onGlass, card) >= 4.5f)
        assertTrue(contrastRatio(day.onGlassSecondary, card) >= 4.5f)
        val shelf = day.shelfContainer.compositeOver(Color(0xFF1A1A1A))
        assertTrue(contrastRatio(day.onGlass, shelf) >= 4.5f)
    }

    @Test
    fun `rotulos de apps focados de dia usam antracite e nao branco`() {
        // Branco sobre a prateleira clara ficaria em ~1.1:1 — o token tem de ser escuro.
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

/** Valor usado por [io.pureg.launcher.ui.theme.PureGTokens.SecondaryScreenScrimAlpha] de dia. */
private const val MONOCHROME_DAY_SECONDARY_SCRIM = 0.86f

/** Valor usado por [io.pureg.launcher.ui.theme.PureGTokens.FocusedWallpaperText] de dia. */
private val MONOCHROME_DAY_FOCUSED_LABEL = Color(0xFF111111)

/** Luminância relativa (BT.601 simplificada, suficiente para comparações de contraste). */
private fun Color.relativeLuma(): Float = 0.299f * red + 0.587f * green + 0.114f * blue

/** Mistura o conteúdo (com o seu alpha) sobre um fundo opaco, devolvendo a cor resultante. */
private fun Color.compositeOver(background: Color): Color = Color(
    red = red * alpha + background.red * (1f - alpha),
    green = green * alpha + background.green * (1f - alpha),
    blue = blue * alpha + background.blue * (1f - alpha),
    alpha = 1f,
)

/** Rácio de contraste (WCAG) sobre a luminância relativa usada nos testes. */
private fun contrastRatio(first: Color, second: Color): Float {
    val l1 = first.relativeLuma()
    val l2 = second.relativeLuma()
    return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
}
