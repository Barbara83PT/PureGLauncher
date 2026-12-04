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
    fun `resolveGlassPalette cobre todas as 3 variantes em Dia, Noite e Crepusculo`() {
        for (variant in LiquidGlassVariant.entries) {
            val day = resolveGlassPalette(variant, DayPeriod.DAY)
            val night = resolveGlassPalette(variant, DayPeriod.NIGHT)
            val twilight = resolveGlassPalette(variant, DayPeriod.TWILIGHT)

            assertEquals(variant, day.variant)
            assertEquals(variant, night.variant)
            assertFalse(day.isNight)
            assertTrue(night.isNight)
            assertTrue(twilight.isNight)
            assertEquals(night, twilight)
        }
    }

    @Test
    fun `Monocromo usa vidro fosco limpo sem efeito espelhado nem gradiente na barra superior`() {
        val monoDay = resolveGlassPalette(LiquidGlassVariant.MONOCHROME_ADAPTIVE, DayPeriod.DAY)
        val monoNight = resolveGlassPalette(LiquidGlassVariant.MONOCHROME_ADAPTIVE, DayPeriod.NIGHT)

        listOf(monoDay, monoNight).forEach { palette ->
            assertFalse(palette.allowMirrorShader)
            assertFalse(palette.allowTopBarSheen)
            assertFalse(palette.usePrismaGradientFocus)
            assertTrue(palette.topbarSheenColors.isEmpty())
            assertTrue(palette.hudTopGradientColors.isEmpty())
            assertEquals(Color.Transparent, palette.hudScrimTop)
            assertTrue(palette.prismaEdgeColors.isEmpty())
        }
    }

    @Test
    fun `Cristal em Modo Dia garante texto antracite #181818 nas capsulas claras`() {
        val cristalDay = resolveGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.DAY)

        assertTrue(cristalDay.isLightCapsuleSurface)
        assertFalse(cristalDay.allowMirrorShader)
        assertEquals(Color(0xFF181818), cristalDay.textPrimary)
        assertEquals(Color(0xFF181818), cristalDay.textOnLightCapsule)
        assertEquals(Color(0xFF181818), cristalDay.focusText)

        // Verifica contraste AAA (>= 7:1) do texto #181818 sobre a cápsula clara composta sobre fundo claro
        val composedPanel = compositeOver(cristalDay.panelGlass, Color(0xFFDDE8F5))
        val ratio = contrastRatio(cristalDay.textPrimary, composedPanel)
        assertTrue("Contraste Cristal Dia esperado >= 7.0, obtido $ratio", ratio >= 7.0)
    }

    @Test
    fun `Prisma aplica reflexo cromatico subtil nas arestas e contraste AAA em Dia e Noite`() {
        val prismaDay = resolveGlassPalette(LiquidGlassVariant.OBSIDIAN_ORIGINAL, DayPeriod.DAY)
        val prismaNight = resolveGlassPalette(LiquidGlassVariant.OBSIDIAN_ORIGINAL, DayPeriod.NIGHT)

        assertTrue(prismaDay.prismaEdgeColors.size >= 3)
        assertTrue(prismaNight.prismaEdgeColors.size >= 3)
        assertTrue(prismaDay.usePrismaGradientFocus)
        assertTrue(prismaNight.usePrismaGradientFocus)
        assertEquals(3, prismaDay.focusGradientColors.size)
        assertEquals(3, prismaNight.focusGradientColors.size)

        val daySurface = compositeOver(prismaDay.panelGlass, Color(0xFFE2ECF8))
        val dayContrast = contrastRatio(prismaDay.textPrimary, daySurface)
        assertTrue("Contraste Prisma Dia esperado >= 7.0, obtido $dayContrast", dayContrast >= 7.0)

        val nightSurface = compositeOver(prismaNight.panelGlass, Color(0xFF0A0D16))
        val nightContrast = contrastRatio(prismaNight.textPrimary, nightSurface)
        assertTrue("Contraste Prisma Noite esperado >= 7.0, obtido $nightContrast", nightContrast >= 7.0)
    }

    @Test
    fun `scrim de Dia e subtil em todas as variantes sem lavar o wallpaper`() {
        for (variant in LiquidGlassVariant.entries) {
            val day = resolveGlassPalette(variant, DayPeriod.DAY)
            assertTrue(
                "Scrim de Dia demasiado opaco em $variant: ${day.scrimOverlay.alpha}",
                day.scrimOverlay.alpha <= 0.10f,
            )
            assertEquals(Color.Transparent, day.hudScrimTop)
        }
    }

    @Test
    fun `resolveDreamCapsuleColorsGlass garante texto antracite em Dia e branco em Noite`() {
        for (variant in LiquidGlassVariant.entries) {
            val dayDream = resolveDreamCapsuleColorsGlass(resolveGlassPalette(variant, DayPeriod.DAY))
            assertTrue(dayDream.isLightSurface)
            assertEquals(Color(0xFF181818), dayDream.contentPrimary)
            assertEquals(Color(0xFF181818), dayDream.iconBadgeTint)

            val nightDream = resolveDreamCapsuleColorsGlass(resolveGlassPalette(variant, DayPeriod.NIGHT))
            assertFalse(nightDream.isLightSurface)
            assertEquals(Color.White, nightDream.contentPrimary)
        }
    }
}
