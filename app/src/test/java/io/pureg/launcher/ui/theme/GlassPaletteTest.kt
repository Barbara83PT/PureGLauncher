package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class GlassPaletteTest {

    private fun relativeLuminance(color: Color): Double {
        fun linear(channel: Float): Double {
            val c = channel.toDouble()
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(color.red) +
            0.7152 * linear(color.green) +
            0.0722 * linear(color.blue)
    }

    private fun compositeOver(fg: Color, bg: Color): Color {
        val a = fg.alpha
        return Color(
            red = fg.red * a + bg.red * (1f - a),
            green = fg.green * a + bg.green * (1f - a),
            blue = fg.blue * a + bg.blue * (1f - a),
            alpha = 1f,
        )
    }

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun `resolveGlassPalette cobre CLEAR_GLASS em Dia, Noite, Nascer e Pôr do Sol`() {
        assertEquals(listOf(LiquidGlassVariant.CLEAR_GLASS), LiquidGlassVariant.entries)
        val day = resolveGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.DAY)
        val night = resolveGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.NIGHT)
        val sunrise = resolveGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.SUNRISE)
        val sunset = resolveGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.SUNSET)

        assertEquals(LiquidGlassVariant.CLEAR_GLASS, day.variant)
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, night.variant)
        assertFalse(day.isNight)
        assertTrue(night.isNight)
        assertTrue(sunrise.isNight)
        assertTrue(sunset.isNight)
        assertEquals(night, sunrise)
        assertEquals(night, sunset)
    }

    @Test
    fun `Cristal em Modo Dia garante texto antracite #191C20 e tokens Stitch nas capsulas claras`() {
        val cristalDay = resolveGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.DAY)

        assertTrue(cristalDay.isLightCapsuleSurface)
        assertFalse(cristalDay.allowMirrorShader)
        assertEquals(Color(0xFF191C20), cristalDay.textPrimary)
        assertEquals(Color(0xFF191C20), cristalDay.textOnLightCapsule)
        assertEquals(Color(0xFF191C20), cristalDay.focusText)
        assertEquals(Color(0xFF0284C7), cristalDay.focusRingColor)
        assertEquals(Color(0xFF0E6BA8), cristalDay.accentContainer)
        assertTrue("cardGlass Dia deve ter alpha >= 0.70f", cristalDay.cardGlass.alpha >= 0.70f)
        assertTrue("chipBg Dia deve ter alpha >= 0.70f", cristalDay.chipBg.alpha >= 0.70f)

        val glassDayScheme = resolveVisualScheme(PureGDesignProfile.GLASS_CRISTAL, DayPeriod.DAY)
        assertTrue("itemNormalBg Dia deve ter alpha >= 0.70f", glassDayScheme.itemNormalBg.alpha >= 0.70f)
        assertEquals(Color(0xFFFFFFFF), glassDayScheme.onPrimaryContainer)
        val primaryContainerRatio = contrastRatio(glassDayScheme.onPrimaryContainer, glassDayScheme.primaryContainer)
        assertTrue("Contraste onPrimaryContainer Glass Dia esperado >= 4.5, obtido $primaryContainerRatio", primaryContainerRatio >= 4.5)

        val composedPanel = compositeOver(cristalDay.panelGlass, Color(0xFFDDE8F5))
        val ratio = contrastRatio(cristalDay.textPrimary, composedPanel)
        assertTrue("Contraste Cristal Dia esperado >= 7.0, obtido $ratio", ratio >= 7.0)
    }

    @Test
    fun `scrim de Dia e subtil sem lavar o wallpaper`() {
        val day = resolveGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.DAY)
        assertTrue(
            "Scrim de Dia demasiado opaco: ${day.scrimOverlay.alpha}",
            day.scrimOverlay.alpha <= 0.10f,
        )
        assertEquals(Color.Transparent, day.hudScrimTop)
    }

    @Test
    fun `resolveDreamCapsuleColorsGlass garante texto antracite em Dia e branco cristalino em Noite`() {
        val dayDream = resolveDreamCapsuleColorsGlass(resolveGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.DAY))
        assertTrue(dayDream.isLightSurface)
        assertEquals(Color(0xFF191C20), dayDream.contentPrimary)
        assertEquals(Color(0xFF191C20), dayDream.iconBadgeTint)

        val nightDream = resolveDreamCapsuleColorsGlass(resolveGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.NIGHT))
        assertFalse(nightDream.isLightSurface)
        assertEquals(Color(0xFFF8FAFC), nightDream.contentPrimary)
    }
}
