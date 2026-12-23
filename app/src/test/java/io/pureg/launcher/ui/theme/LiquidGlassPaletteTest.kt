package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.screensaver.PureGDreamService
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

class LiquidGlassPaletteTest {

    private val clearDay = resolveLiquidGlassPalette(
        variant = LiquidGlassVariant.CLEAR_GLASS,
        period = DayPeriod.DAY,
    )
    private val clearNight = resolveLiquidGlassPalette(
        variant = LiquidGlassVariant.CLEAR_GLASS,
        period = DayPeriod.NIGHT,
    )

    @Test
    fun `NightFallback e noturno e resolve para CLEAR_GLASS`() {
        assertTrue(LiquidGlassPalette.NightFallback.isNight)
        assertEquals(
            resolveLiquidGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.NIGHT),
            LiquidGlassPalette.NightFallback,
        )
    }

    @Test
    fun `cristal adapta capsulas claras em Dia com texto #191C20 e vidro escuro em Noite`() {
        assertTrue("painel Cristal diurno claro", clearDay.panelGlass.relativeLuma() > 0.85f)
        assertEquals(Color(0xFF191C20), clearDay.onGlass)
        assertTrue("painel Cristal noturno escuro", clearNight.panelGlass.relativeLuma() < 0.2f)
        assertEquals(Color(0xFFF8FAFC), clearNight.onGlass)
        assertTrue("painel Cristal diurno translúcido", clearDay.panelGlass.alpha in 0.56f..0.75f)
        assertTrue("painel Cristal noturno translúcido (WCAG AA)", clearNight.panelGlass.alpha in 0.68f..0.82f)
        assertNotEquals(clearDay.onGlass, clearNight.onGlass)
    }

    @Test
    fun `clear glass nascer e pôr do sol usam o acabamento noturno`() {
        val clearSunrise = resolveLiquidGlassPalette(
            variant = LiquidGlassVariant.CLEAR_GLASS,
            period = DayPeriod.SUNRISE,
        )
        val clearSunset = resolveLiquidGlassPalette(
            variant = LiquidGlassVariant.CLEAR_GLASS,
            period = DayPeriod.SUNSET,
        )
        assertEquals(clearNight, clearSunrise)
        assertEquals(clearNight, clearSunset)
        assertTrue(clearSunrise.isNight)
        assertTrue(clearSunset.isNight)
        assertFalse(clearDay.isNight)
    }

    @Test
    fun `fallback de dia noite sem cena segue janela canonica em paridade com DreamService e respeita cenas`() {
        assertEquals(DayPeriod.NIGHT, liquidGlassDayPeriod(null, hourOfDay = 6))
        assertEquals(DayPeriod.SUNRISE, liquidGlassDayPeriod(null, hourOfDay = 7))
        assertEquals(DayPeriod.SUNRISE, liquidGlassDayPeriod(null, hourOfDay = 7, minuteOfHour = 15))
        assertEquals(DayPeriod.DAY, liquidGlassDayPeriod(null, hourOfDay = 12))
        assertEquals(DayPeriod.DAY, liquidGlassDayPeriod(null, hourOfDay = 18))
        assertEquals(DayPeriod.SUNSET, liquidGlassDayPeriod(null, hourOfDay = 18, minuteOfHour = 45))
        assertEquals(DayPeriod.SUNSET, liquidGlassDayPeriod(null, hourOfDay = 19))
        assertEquals(DayPeriod.NIGHT, liquidGlassDayPeriod(null, hourOfDay = 23))

        // Paridade exata Launcher vs PureGDreamService nas faixas críticas 07:15 e 18:45 (e bordas)
        val times = listOf(6 to 0, 7 to 15, 12 to 0, 18 to 0, 18 to 45, 22 to 30)
        for ((hour, minute) in times) {
            val tickMillis: Long = LocalDateTime.of(2026, 5, 10, hour, minute)
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli()
            val dreamPeriod = PureGDreamService.fallbackDreamDayPeriod(tickMillis, ZoneOffset.UTC)
            val launcherPeriod = liquidGlassDayPeriod(null, hourOfDay = hour, minuteOfHour = minute)
            assertEquals(
                "Paridade Dia/Noite falhou às %02d:%02d".format(hour, minute),
                dreamPeriod,
                launcherPeriod,
            )
            val dreamPalette = resolveLiquidGlassPalette(period = dreamPeriod)
            val launcherPalette = resolveLiquidGlassPalette(period = launcherPeriod)
            assertEquals(dreamPalette.isNight, launcherPalette.isNight)
        }

        // SUNRISE e SUNSET permanecem escuros por decisão visual intencional
        assertTrue(resolveLiquidGlassPalette(period = liquidGlassDayPeriod(null, 7, 15)).isNight)
        assertTrue(resolveLiquidGlassPalette(period = liquidGlassDayPeriod(null, 18, 45)).isNight)

        assertEquals(DayPeriod.DAY, liquidGlassDayPeriod(DayPeriod.DAY))
        assertEquals(DayPeriod.SUNRISE, liquidGlassDayPeriod(DayPeriod.SUNRISE))
        assertEquals(DayPeriod.SUNSET, liquidGlassDayPeriod(DayPeriod.SUNSET))
        assertEquals(DayPeriod.NIGHT, liquidGlassDayPeriod(DayPeriod.NIGHT))
    }

    @Test
    fun `resolveDreamCapsuleColors garante contraste wcag aaa em Dia e Noite para Cristal`() {
        val brightSky = Color(0xFFF2F6FA)
        val dayColors = resolveDreamCapsuleColors(clearDay)
        assertTrue(dayColors.isLightSurface)
        val dayOverSky = dayColors.surface.compositeOver(brightSky)
        assertTrue(contrastRatio(dayColors.contentPrimary, dayOverSky) >= 7.0f)
        assertTrue(contrastRatio(dayColors.contentSecondary, dayOverSky) >= 7.0f)

        val nightColors = resolveDreamCapsuleColors(clearNight)
        assertFalse(nightColors.isLightSurface)
        val nightOverDark = nightColors.surface.compositeOver(Color.Black)
        assertTrue(contrastRatio(nightColors.contentPrimary, nightOverDark) >= 7.0f)
    }

    @Test
    fun `ilha dinamica focada usa conteudo de alto contraste em Cristal Dia e Noite`() {
        listOf(clearDay, clearNight).forEach { palette ->
            assertEquals(palette.focusPill, palette.hudSurfaceFocused)
            val backdrop = if (palette.isNight) Color(0xFF090C11) else Color(0xFFEAEAEA)
            val composedFocusBg = palette.hudSurfaceFocused.compositeOver(backdrop)
            val titleContrast = contrastRatio(palette.onFocusPill, composedFocusBg)
            assertTrue("título da ilha focada com contraste $titleContrast", titleContrast >= 4.5f)
        }
    }
}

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
