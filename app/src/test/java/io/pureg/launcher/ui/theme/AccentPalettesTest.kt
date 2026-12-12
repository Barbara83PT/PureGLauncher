package io.pureg.launcher.ui.theme

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccentPalettesTest {

    @Test
    fun `paletas persistem por storedValue e invertem para o default`() {
        assertEquals(ExpressiveAccentPalette.PUREG, ExpressiveAccentPalette.fromStored("pureg"))
        assertEquals(ExpressiveAccentPalette.GLACIAL, ExpressiveAccentPalette.fromStored("GLACIAL"))
        assertEquals(ExpressiveAccentPalette.CORAL, ExpressiveAccentPalette.fromStored("coral"))
        assertEquals(ExpressiveAccentPalette.PUREG, ExpressiveAccentPalette.fromStored(null))

        assertEquals(PrismaAccentPalette.AURORA_PG, PrismaAccentPalette.fromStored("aurora_pg"))
        assertEquals(PrismaAccentPalette.ESMERALDA, PrismaAccentPalette.fromStored("ESMERALDA"))
        assertEquals(PrismaAccentPalette.OCASO, PrismaAccentPalette.fromStored("ocaso"))
        assertEquals(PrismaAccentPalette.AURORA_PG, PrismaAccentPalette.fromStored("desconhecido"))

        assertEquals(GlyphAccentPalette.CLASSICO, GlyphAccentPalette.fromStored("classico"))
        assertEquals(GlyphAccentPalette.CIANO_PUREG, GlyphAccentPalette.fromStored("ciano_pureg"))
        assertEquals(GlyphAccentPalette.CARMESIM, GlyphAccentPalette.fromStored("CARMESIM"))
        assertEquals(GlyphAccentPalette.CLASSICO, GlyphAccentPalette.fromStored(null))
    }

    @Test
    fun `resolveVisualScheme aplica a paleta apenas no perfil correspondente`() {
        val expressiveGlacial = resolveVisualScheme(
            PureGDesignProfile.MATERIAL_EXPRESSIVE,
            DayPeriod.NIGHT,
            AccentPaletteSelection(expressive = ExpressiveAccentPalette.GLACIAL),
        )
        assertEquals(ExpressiveAccentPalette.GLACIAL.nightPrimary, expressiveGlacial.primary)
        assertEquals(ExpressiveAccentPalette.GLACIAL.nightTertiary, expressiveGlacial.activeAccent)
        assertNotEquals(
            resolveVisualScheme(PureGDesignProfile.MATERIAL_EXPRESSIVE, DayPeriod.NIGHT).primary,
            expressiveGlacial.primary,
        )

        val prismaOcaso = resolveVisualScheme(
            PureGDesignProfile.GLASS_PRISMA,
            DayPeriod.DAY,
            AccentPaletteSelection(prisma = PrismaAccentPalette.OCASO),
        )
        assertEquals(PrismaAccentPalette.OCASO.dayPrimary, prismaOcaso.primary)

        val glyphCarmesim = resolveVisualScheme(
            PureGDesignProfile.NOTHING_GLYPH,
            DayPeriod.NIGHT,
            AccentPaletteSelection(glyph = GlyphAccentPalette.CARMESIM),
        )
        assertEquals(GlyphAccentPalette.CARMESIM.nightPrimary, glyphCarmesim.primary)

        val tonalUnaffected = resolveVisualScheme(
            PureGDesignProfile.MATERIAL_TONAL,
            DayPeriod.NIGHT,
            AccentPaletteSelection(expressive = ExpressiveAccentPalette.CORAL),
        )
        assertEquals(
            resolveVisualScheme(PureGDesignProfile.MATERIAL_TONAL, DayPeriod.NIGHT).primary,
            tonalUnaffected.primary,
        )
        assertTrue(tonalUnaffected.primary != ExpressiveAccentPalette.CORAL.nightPrimary)
    }
}
