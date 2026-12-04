package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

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
    fun `foco inverte entre dia e noite (capsula preta com texto branco vs branca com texto preto)`() {
        assertTrue("cápsula de foco diurna devia ser preta", day.focusPill.relativeLuma() < 0.2f)
        assertTrue("conteúdo de foco diurno devia ser branco", day.onFocusPill.relativeLuma() > 0.7f)
        assertTrue("cápsula de foco noturna devia ser branca", night.focusPill.relativeLuma() > 0.7f)
        assertTrue("conteúdo de foco noturno devia ser preto", night.onFocusPill.relativeLuma() < 0.2f)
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
    fun `a variante e monocromatica estrita (R = G = B nos tokens estruturais)`() {
        listOf(day, night).forEach { palette ->
            listOf(
                palette.panelGlass,
                palette.panelScrim,
                palette.cardGlass,
                palette.cardFocusedGlass,
                palette.elevatedGlass,
                palette.surfaceSelected,
                palette.topBarFloatingBackground,
                palette.shelfContainer,
                palette.onGlass,
                palette.onGlassSecondary,
                palette.onWallpaper,
                palette.focusPill,
                palette.onFocusPill,
                palette.borderSoft,
                palette.borderStrong,
                palette.borderSubtle,
                palette.borderSelected,
                palette.borderFocused,
                palette.hudSurface,
                palette.hudSurfaceFocused,
                palette.hudBorder,
                palette.hudScrimTop,
                palette.scrim,
                palette.background,
                palette.primary,
                palette.tertiary,
                palette.switchOnTrack,
                palette.switchOffTrack,
            ).forEach { color ->
                assertEquals(
                    "canal R devia igualar G em $color",
                    color.red,
                    color.green,
                    0.002f,
                )
                assertEquals(
                    "canal G devia igualar B em $color",
                    color.green,
                    color.blue,
                    0.002f,
                )
            }
            palette.accentSequence.forEach { color ->
                assertEquals(color.red, color.green, 0.002f)
                assertEquals(color.green, color.blue, 0.002f)
            }
        }
    }

    @Test
    fun `prateleira adapta o acabamento (vidro claro leitoso de dia, fumado de noite) com borda especular`() {
        // Dia: vidro claro leitoso, coerente com os rótulos antracite por cima.
        assertTrue(day.shelfContainer.relativeLuma() > 0.6f)
        // Noite: contentor escuro translúcido (fumado) para os rótulos brancos.
        assertTrue(night.shelfContainer.relativeLuma() < 0.35f)
        // …com borda especular clara e translúcida em ambos.
        assertTrue(day.shelfSpecularBorder.alpha in 0.1f..0.9f)
        assertTrue(night.shelfSpecularBorder.alpha in 0.1f..0.9f)
        assertTrue(day.shelfSpecularBorder.relativeLuma() > 0.7f)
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
        // Pior caso diurno: céu brilhante a atravessar a cápsula de vidro resolvida pelo
        // DreamService/overlay — a cápsula branca leitosa quase opaca garante o contraste.
        val dayCapsule = resolveDreamCapsuleSurface(day).compositeOver(Color.White)
        assertTrue("cápsula diurna devia ser clara", dayCapsule.relativeLuma() > 0.6f)
        val dayContrast = contrastRatio(day.onGlass, dayCapsule)
        assertTrue("hora/meteorologia de dia com contraste $dayContrast", dayContrast >= 4.5f)

        // Data em OnSurfaceSecondary (16sp) também tem de cumprir WCAG AA sobre a cápsula.
        val dateContrast = contrastRatio(day.onGlassSecondary, dayCapsule)
        assertTrue("data diurna com contraste $dateContrast", dateContrast >= 4.5f)

        // Noite: cápsula fumada sobre o pior caso (wallpaper já escuro) com texto branco.
        val nightCapsule = resolveDreamCapsuleSurface(night).compositeOver(Color.Black)
        val nightContrast = contrastRatio(night.onGlass, nightCapsule)
        assertTrue("hora/meteorologia de noite com contraste $nightContrast", nightContrast >= 4.5f)
    }

    @Test
    fun `capsula do dreamservice e clara de dia e fumada de noite`() {
        assertTrue(resolveDreamCapsuleSurface(day).relativeLuma() > 0.9f)
        assertTrue(resolveDreamCapsuleSurface(day).alpha >= 0.94f)
        assertEquals(night.panelGlass, resolveDreamCapsuleSurface(night))
        // A cápsula diurna nunca é branco puro opaco: mantém o véu leitoso translúcido.
        assertTrue(resolveDreamCapsuleSurface(day).alpha < 1f)
    }

    @Test
    fun `capsula diurna mantem contraste wcag mesmo sobre ceu claro extremo`() {
        // Cenário reportado: céu claro/nublado por trás da cápsula do relógio.
        val brightSky = Color(0xFFF2F6FA)
        val capsule = resolveDreamCapsuleSurface(day).compositeOver(brightSky)
        assertTrue(contrastRatio(day.onGlass, capsule) >= 4.5f)
        assertTrue(contrastRatio(day.onGlassSecondary, capsule) >= 4.5f)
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
        // No MONOCHROME_ADAPTIVE o "verde" de estado passa para onGlass: antracite de dia,
        // branco de noite — sem cores fixas fora da paleta.
        assertTrue(day.onGlass.relativeLuma() < 0.2f)
        assertTrue(night.onGlass.relativeLuma() > 0.9f)
    }

    @Test
    fun `opacidades dos paineis respeitam a especificacao (~90 porcento dia, 84-88 porcento noite)`() {
        assertTrue("painel diurno devia ter ~90% de opacidade", day.panelGlass.alpha in 0.88f..0.92f)
        assertTrue("painel noturno devia ter 84-88% de opacidade", night.panelGlass.alpha in 0.84f..0.88f)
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
    fun `clear glass mantem sempre painel de vidro escuro (dia e noite)`() {
        assertTrue("painel CLEAR diurno devia ser escuro", clearDay.panelGlass.relativeLuma() < 0.2f)
        assertTrue("painel CLEAR noturno devia ser escuro", clearNight.panelGlass.relativeLuma() < 0.2f)
        assertTrue(clearDay.background.relativeLuma() < 0.2f)
        assertTrue(clearNight.background.relativeLuma() < 0.2f)
    }

    @Test
    fun `clear glass foca em capsula branca F4F5F7 com conteudo antracite 141619`() {
        listOf(clearDay, clearNight).forEach { palette ->
            assertEquals(Color(0xFFF4F5F7), palette.focusPill)
            assertEquals(Color(0xFF141619), palette.onFocusPill)
            assertEquals(Color(0xFFF4F5F7), palette.hudSurfaceFocused)
        }
    }

    @Test
    fun `cristal usa cartoes de apps quase transparentes (7 a 13 porcento)`() {
        // Cristal: mais transparente que antes para deixar o wallpaper respirar.
        assertTrue(clearDay.cardGlass.alpha in 0.07f..0.13f)
        assertTrue(clearNight.cardGlass.alpha in 0.07f..0.13f)
    }

    @Test
    fun `cristal tem paineis de vidro translucidos com contraste garantido`() {
        // 60–72 % no dia (WCAG AA sobre céu claro), 50–65 % à noite.
        assertTrue("painel Cristal diurno", clearDay.panelGlass.alpha in 0.60f..0.72f)
        assertTrue("painel Cristal noturno", clearNight.panelGlass.alpha in 0.50f..0.65f)
        // Borda especular fina, mais luminosa que a média.
        assertTrue(clearDay.borderStrong.relativeLuma() > 0.7f)
    }

    @Test
    fun `clear glass densifica o scrim fumado no modo dia sem inverter a estetica`() {
        assertTrue(clearDay.panelGlass.alpha > clearNight.panelGlass.alpha)
        assertTrue(clearDay.scrim.alpha > clearNight.scrim.alpha)
        assertTrue(clearDay.shelfContainer.alpha > clearNight.shelfContainer.alpha)
        assertTrue("texto sobre vidro devia ser branco puro", clearDay.onGlass.relativeLuma() > 0.9f)
        assertTrue("texto sobre vidro devia ser branco puro", clearNight.onGlass.relativeLuma() > 0.9f)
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
    fun `prisma usa base obsidiana translucida (85 a 93 porcento) com acentos PureG`() {
        listOf(obsidianDay, obsidianNight).forEach { palette ->
            assertTrue(palette.panelGlass.relativeLuma() < 0.05f)
            // Prisma: vidro obsidiana translúcido (deixa respirar o wallpaper).
            assertTrue(palette.panelGlass.alpha in 0.85f..0.93f)
            // Acentos de assinatura PureG presentes no prisma.
            assertEquals(5, palette.accentSequence.size)
            assertTrue(
                "prisma devia incluir o azul PureG",
                palette.accentSequence.any { it.blue > 0.5f && it.red < 0.5f },
            )
            assertTrue(
                "prisma devia incluir a rosa PureG",
                palette.accentSequence.any { it.red > 0.8f && it.blue > 0.4f },
            )
            // Bordas luminosas com tinta PureG (não branco puro).
            assertTrue(palette.borderStrong.blue >= palette.borderStrong.red)
            assertTrue(palette.borderFocused.relativeLuma() > 0.5f)
        }
    }

    @Test
    fun `prisma usa cartoes obsidiana escuros que preservam as cores originais`() {
        listOf(obsidianDay, obsidianNight).forEach { palette ->
            assertTrue(palette.cardGlass.alpha in 0.88f..0.95f)
            assertTrue(palette.cardGlass.relativeLuma() < 0.05f)
        }
    }

    @Test
    fun `prisma foca em capsula clara F5F7FA com conteudo preto 0A0B0E`() {
        listOf(obsidianDay, obsidianNight).forEach { palette ->
            assertEquals(Color(0xFFF5F7FA), palette.focusPill)
            assertEquals(Color(0xFF0A0B0E), palette.onFocusPill)
            assertEquals(Color(0xFFF5F7FA), palette.hudSurfaceFocused)
        }
    }

    @Test
    fun `prisma mantem a base obsidiana de dia e de noite`() {
        // Sem adaptação Dia/Noite além do registo do período: contraste máximo constante.
        assertEquals(obsidianDay.panelGlass, obsidianNight.panelGlass)
        assertEquals(obsidianDay.cardGlass, obsidianNight.cardGlass)
        assertEquals(obsidianDay.scrim, obsidianNight.scrim)
        assertEquals(obsidianDay.shelfContainer, obsidianNight.shelfContainer)
        assertEquals(Color(0xFFF5F7FA), obsidianDay.onGlass)
        assertEquals(Color(0xFF9AA3B2), obsidianDay.onGlassSecondary)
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
        // Sem wallpaper dinâmico o fundo é o gradiente estático escuro (0xFF090C12):
        // a paleta tem de usar o acabamento noturno para o texto claro ficar legível.
        assertEquals(DayPeriod.NIGHT, liquidGlassDayPeriod(null))
        assertEquals(DayPeriod.DAY, liquidGlassDayPeriod(DayPeriod.DAY))
        assertEquals(DayPeriod.TWILIGHT, liquidGlassDayPeriod(DayPeriod.TWILIGHT))
        assertEquals(DayPeriod.NIGHT, liquidGlassDayPeriod(DayPeriod.NIGHT))
    }

    @Test
    fun `ilha dinamica focada usa conteudo de alto contraste em todas as variantes`() {
        // Par fundo/conteúdo usado pela Ilha Dinâmica no estado focado/expandido:
        // fundo HudSurfaceFocused (== FocusSurface) e conteúdo FocusContent (título) +
        // FocusContent com alpha 0.78 (subtítulo), como aplicado no DynamicMediaIsland.
        val palettes = listOf(day, night, clearDay, clearNight, obsidianDay, obsidianNight)
        palettes.forEach { palette ->
            assertEquals(palette.focusPill, palette.hudSurfaceFocused)
            val titleContrast = contrastRatio(palette.onFocusPill, palette.hudSurfaceFocused)
            val secondaryColor = palette.onFocusPill
                .copy(alpha = 0.78f)
                .compositeOver(palette.hudSurfaceFocused)
            val secondaryContrast = contrastRatio(secondaryColor, palette.hudSurfaceFocused)
            assertTrue("título da ilha focada com contraste $titleContrast", titleContrast >= 4.5f)
            assertTrue(
                "subtítulo da ilha focada com contraste $secondaryContrast",
                secondaryContrast >= 3.0f,
            )
        }
    }
}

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
