package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contratos de paleta PureG Glass (alinhados com `glass-lab.html` da Etapa 3):
 * - Monocromo: vidro fosco limpo e uniforme (Dia claro, Noite escuro), sem espelhado.
 * - Cristal: translucidez leve com texto antracite #181818 garantido nas cápsulas claras de Dia.
 * - Prisma: reflexo cromático subtil PureG nas arestas e contraste AAA em Dia e Noite.
 */
class LiquidGlassPaletteTest {

    private val day = resolveLiquidGlassPalette(
        variant = LiquidGlassVariant.MONOCHROME_ADAPTIVE,
        period = DayPeriod.DAY,
    )
    private val night = resolveLiquidGlassPalette(
        variant = LiquidGlassVariant.MONOCHROME_ADAPTIVE,
        period = DayPeriod.NIGHT,
    )
    private val clearDay = resolveLiquidGlassPalette(
        variant = LiquidGlassVariant.CLEAR_GLASS,
        period = DayPeriod.DAY,
    )
    private val clearNight = resolveLiquidGlassPalette(
        variant = LiquidGlassVariant.CLEAR_GLASS,
        period = DayPeriod.NIGHT,
    )
    private val obsidianDay = resolveLiquidGlassPalette(
        variant = LiquidGlassVariant.OBSIDIAN_ORIGINAL,
        period = DayPeriod.DAY,
    )
    private val obsidianNight = resolveLiquidGlassPalette(
        variant = LiquidGlassVariant.OBSIDIAN_ORIGINAL,
        period = DayPeriod.NIGHT,
    )

    @Test
    fun `dia usa painel de vidro claro e noite usa painel escuro`() {
        assertTrue("painel diurno devia ser claro", day.panelGlass.relativeLuma() > 0.7f)
        assertTrue("painel noturno devia ser escuro", night.panelGlass.relativeLuma() < 0.2f)
    }

    @Test
    fun `foco adapta entre dia e noite mantendo alto contraste`() {
        val dayFocusBg = day.focusPill.compositeOver(Color(0xFFEAEAEA))
        assertTrue("foco diurno devia ser claro com texto antracite", dayFocusBg.relativeLuma() > 0.8f)
        assertTrue("conteúdo de foco diurno devia ser antracite", day.onFocusPill.relativeLuma() < 0.2f)
        assertTrue("contraste foco diurno >= 7:1", contrastRatio(day.onFocusPill, dayFocusBg) >= 7.0f)

        val nightFocusBg = night.focusPill.compositeOver(Color(0xFF14161A))
        assertTrue("conteúdo de foco noturno devia ser branco", night.onFocusPill.relativeLuma() > 0.9f)
        assertTrue("contraste foco noturno >= 4.5:1", contrastRatio(night.onFocusPill, nightFocusBg) >= 4.5f)
    }

    @Test
    fun `texto sobre vidro e antracite de dia e branco de noite`() {
        assertTrue(day.onGlass.relativeLuma() < 0.2f)
        assertTrue(night.onGlass.relativeLuma() > 0.9f)
        assertNotEquals(day.onGlass, night.onGlass)
    }

    @Test
    fun `twilight usa o acabamento noturno`() {
        val twilight = resolveLiquidGlassPalette(
            variant = LiquidGlassVariant.MONOCHROME_ADAPTIVE,
            period = DayPeriod.TWILIGHT,
        )
        assertEquals(night, twilight)
        assertTrue(twilight.isNight)
        assertFalse(day.isNight)
    }

    @Test
    fun `a variante monocromo mantem neutralidade acromatica nos tokens estruturais`() {
        listOf(day, night).forEach { palette ->
            listOf(
                palette.panelGlass,
                palette.cardGlass,
                palette.elevatedGlass,
                palette.topBarFloatingBackground,
                palette.onGlass,
                palette.onWallpaper,
                palette.focusPill,
                palette.onFocusPill,
                palette.primary,
            ).forEach { color ->
                val spread = maxOf(color.red, color.green, color.blue) -
                    minOf(color.red, color.green, color.blue)
                assertTrue("cor neutra esperada em $color (spread=$spread)", spread <= 0.05f)
            }
        }
    }

    @Test
    fun `prateleira adapta o acabamento (vidro claro de dia, fumado de noite) com borda limpa`() {
        assertTrue(day.shelfContainer.relativeLuma() > 0.6f)
        assertTrue(night.shelfContainer.relativeLuma() < 0.35f)
        assertTrue(day.shelfSpecularBorder.alpha in 0.1f..0.9f)
        assertTrue(night.shelfSpecularBorder.alpha in 0.1f..0.9f)
    }

    @Test
    fun `prateleira de dia mantem contraste wcag com rotulos escuros sobre ceu claro e paisagem escura`() {
        val overBrightSky = day.shelfContainer.compositeOver(Color.White)
        val overDarkLandscape = day.shelfContainer.compositeOver(Color(0xFF222222))
        val skyContrast = contrastRatio(day.onGlass, overBrightSky)
        val landscapeContrast = contrastRatio(day.onGlass, overDarkLandscape)
        assertTrue("rótulo sobre céu claro com contraste $skyContrast", skyContrast >= 4.5f)
        assertTrue("rótulo sobre paisagem escura com contraste $landscapeContrast", landscapeContrast >= 4.5f)
    }

    @Test
    fun `dreamservice em modo dia usa texto antracite com contraste wcag sobre capsula de vidro clara`() {
        val dayCapsule = resolveDreamCapsuleSurface(day).compositeOver(Color.White)
        assertTrue("cápsula diurna devia ser clara", dayCapsule.relativeLuma() > 0.6f)
        val dayContrast = contrastRatio(day.onGlass, dayCapsule)
        assertTrue("hora/meteorologia de dia com contraste $dayContrast", dayContrast >= 4.5f)

        val dreamDay = resolveDreamCapsuleColors(day)
        val dateContrast = contrastRatio(dreamDay.contentSecondary, dayCapsule)
        assertTrue("data diurna com contraste $dateContrast", dateContrast >= 4.5f)

        val nightCapsule = resolveDreamCapsuleSurface(night).compositeOver(Color.Black)
        val nightContrast = contrastRatio(night.onGlass, nightCapsule)
        assertTrue("hora/meteorologia de noite com contraste $nightContrast", nightContrast >= 4.5f)
    }

    @Test
    fun `capsula do dreamservice e clara de dia e fumada de noite`() {
        assertTrue(resolveDreamCapsuleSurface(day).relativeLuma() > 0.9f)
        assertTrue(resolveDreamCapsuleSurface(day).alpha >= 0.94f)
        assertEquals(night.panelGlass, resolveDreamCapsuleSurface(night))
        assertTrue(resolveDreamCapsuleSurface(day).alpha < 1f)
    }

    @Test
    fun `capsula diurna mantem contraste wcag mesmo sobre ceu claro extremo`() {
        val brightSky = Color(0xFFF2F6FA)
        val dreamDay = resolveDreamCapsuleColors(day)
        val capsule = dreamDay.surface.compositeOver(brightSky)
        assertTrue(contrastRatio(dreamDay.contentPrimary, capsule) >= 7.0f)
        assertTrue(contrastRatio(dreamDay.contentSecondary, capsule) >= 7.0f)
    }

    @Test
    fun `resolveDreamCapsuleColors garante contraste wcag aaa em todas as variantes em dia e noite`() {
        val brightSky = Color(0xFFF2F6FA)
        val dayPalettes = listOf(
            "MONOCHROME" to day,
            "CLEAR_GLASS" to clearDay,
            "OBSIDIAN" to obsidianDay,
        )
        dayPalettes.forEach { (name, palette) ->
            val colors = resolveDreamCapsuleColors(palette)
            assertTrue("variante $name em Dia deve usar superfície clara", colors.isLightSurface)
            val surfaceOverSky = colors.surface.compositeOver(brightSky)
            val primaryContrast = contrastRatio(colors.contentPrimary, surfaceOverSky)
            val secondaryContrast = contrastRatio(colors.contentSecondary, surfaceOverSky)
            assertTrue(
                "variante $name Dia primário com contraste insuficiente: $primaryContrast",
                primaryContrast >= 7.0f,
            )
            assertTrue(
                "variante $name Dia secundário com contraste insuficiente: $secondaryContrast",
                secondaryContrast >= 7.0f,
            )
        }

        val nightPalettes = listOf(
            "MONOCHROME" to night,
            "CLEAR_GLASS" to clearNight,
            "OBSIDIAN" to obsidianNight,
        )
        nightPalettes.forEach { (name, palette) ->
            val colors = resolveDreamCapsuleColors(palette)
            assertTrue("variante $name em Noite deve usar superfície escura", !colors.isLightSurface)
            val surfaceOverDark = colors.surface.compositeOver(Color.Black)
            val primaryContrast = contrastRatio(colors.contentPrimary, surfaceOverDark)
            assertTrue(
                "variante $name Noite primário com contraste insuficiente: $primaryContrast",
                primaryContrast >= 7.0f,
            )
        }
    }

    @Test
    fun `cores de estado positivas sao monocromaticas de alto contraste no modo dia`() {
        assertTrue(day.onGlass.relativeLuma() < 0.2f)
        assertTrue(night.onGlass.relativeLuma() > 0.9f)
    }

    @Test
    fun `opacidades dos paineis monocromo respeitam glass-lab html`() {
        assertTrue("painel diurno ~80% de opacidade", day.panelGlass.alpha in 0.75f..0.85f)
        assertTrue("painel noturno ~70% de opacidade", night.panelGlass.alpha in 0.65f..0.75f)
    }

    @Test
    fun `NightFallback e noturno e a resolucao e estavel`() {
        assertTrue(LiquidGlassPalette.NightFallback.isNight)
        assertEquals(
            resolveLiquidGlassPalette(LiquidGlassVariant.MONOCHROME_ADAPTIVE, DayPeriod.NIGHT),
            LiquidGlassPalette.NightFallback,
        )
    }

    @Test
    fun `cristal adapta capsulas claras em Dia com texto #181818 e vidro escuro em Noite`() {
        assertTrue("painel Cristal diurno claro", clearDay.panelGlass.relativeLuma() > 0.85f)
        assertEquals(Color(0xFF181818), clearDay.onGlass)
        assertTrue("painel Cristal noturno escuro", clearNight.panelGlass.relativeLuma() < 0.2f)
        assertEquals(Color.White, clearNight.onGlass)
        assertTrue("painel Cristal diurno translúcido", clearDay.panelGlass.alpha in 0.60f..0.75f)
        assertTrue("painel Cristal noturno translúcido", clearNight.panelGlass.alpha in 0.40f..0.55f)
    }

    @Test
    fun `clear glass twilight usa o acabamento noturno`() {
        val clearTwilight = resolveLiquidGlassPalette(
            variant = LiquidGlassVariant.CLEAR_GLASS,
            period = DayPeriod.TWILIGHT,
        )
        assertEquals(clearNight, clearTwilight)
        assertTrue(clearTwilight.isNight)
    }

    @Test
    fun `prisma adapta Dia e Noite com contraste AAA e acentos PureG`() {
        assertTrue("painel Prisma diurno claro", obsidianDay.panelGlass.relativeLuma() > 0.85f)
        assertTrue("painel Prisma diurno alta opacidade", obsidianDay.panelGlass.alpha in 0.84f..0.92f)
        assertEquals(Color(0xFF090C12), obsidianDay.onGlass)

        assertTrue("painel Prisma noturno escuro", obsidianNight.panelGlass.relativeLuma() < 0.12f)
        assertTrue("painel Prisma noturno translúcido", obsidianNight.panelGlass.alpha in 0.76f..0.86f)
        assertEquals(Color.White, obsidianNight.onGlass)

        listOf(obsidianDay, obsidianNight).forEach { palette ->
            assertEquals(5, palette.accentSequence.size)
            assertTrue(
                "prisma devia incluir o azul PureG",
                palette.accentSequence.any { it.blue > 0.5f && it.red < 0.5f },
            )
            assertTrue(
                "prisma devia incluir a rosa PureG",
                palette.accentSequence.any { it.red > 0.8f && it.blue > 0.4f },
            )
        }
    }

    @Test
    fun `prisma twilight usa o acabamento noturno`() {
        val obsidianTwilight = resolveLiquidGlassPalette(
            variant = LiquidGlassVariant.OBSIDIAN_ORIGINAL,
            period = DayPeriod.TWILIGHT,
        )
        assertEquals(obsidianNight, obsidianTwilight)
        assertTrue(obsidianTwilight.isNight)
        assertFalse(obsidianDay.isNight)
    }

    @Test
    fun `fallback de dia noite sem cena forca NIGHT (fundo estatico escuro)`() {
        assertEquals(DayPeriod.NIGHT, liquidGlassDayPeriod(null))
        assertEquals(DayPeriod.DAY, liquidGlassDayPeriod(DayPeriod.DAY))
        assertEquals(DayPeriod.TWILIGHT, liquidGlassDayPeriod(DayPeriod.TWILIGHT))
        assertEquals(DayPeriod.NIGHT, liquidGlassDayPeriod(DayPeriod.NIGHT))
    }

    @Test
    fun `ilha dinamica focada usa conteudo de alto contraste em todas as variantes`() {
        val palettes = listOf(day, night, clearDay, clearNight, obsidianDay, obsidianNight)
        palettes.forEach { palette ->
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
