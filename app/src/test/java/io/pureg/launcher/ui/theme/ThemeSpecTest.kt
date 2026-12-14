package io.pureg.launcher.ui.theme

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeSpecTest {

    @Test
    fun `resolveDesignProfile mapeia todas as 9 combinacoes de familia e variante`() {
        assertEquals(
            PureGDesignProfile.MATERIAL_TONAL,
            resolveDesignProfile(MenuThemeMode.GOOGLE_TV, MaterialVariant.TONAL, LiquidGlassVariant.CLEAR_GLASS, NothingVariant.DOT),
        )
        assertEquals(
            PureGDesignProfile.MATERIAL_EXPRESSIVE,
            resolveDesignProfile(MenuThemeMode.GOOGLE_TV, MaterialVariant.EXPRESSIVE, LiquidGlassVariant.CLEAR_GLASS, NothingVariant.DOT),
        )
        assertEquals(
            PureGDesignProfile.MATERIAL_OLED,
            resolveDesignProfile(MenuThemeMode.GOOGLE_TV, MaterialVariant.OLED, LiquidGlassVariant.CLEAR_GLASS, NothingVariant.DOT),
        )

        assertEquals(
            PureGDesignProfile.GLASS_MONOCHROME,
            resolveDesignProfile(MenuThemeMode.LIQUID_GLASS, MaterialVariant.TONAL, LiquidGlassVariant.MONOCHROME_ADAPTIVE, NothingVariant.DOT),
        )
        assertEquals(
            PureGDesignProfile.GLASS_CRISTAL,
            resolveDesignProfile(MenuThemeMode.LIQUID_GLASS, MaterialVariant.TONAL, LiquidGlassVariant.CLEAR_GLASS, NothingVariant.DOT),
        )
        assertEquals(
            PureGDesignProfile.GLASS_PRISMA,
            resolveDesignProfile(MenuThemeMode.LIQUID_GLASS, MaterialVariant.TONAL, LiquidGlassVariant.OBSIDIAN_ORIGINAL, NothingVariant.DOT),
        )

        assertEquals(
            PureGDesignProfile.NOTHING_DOT,
            resolveDesignProfile(MenuThemeMode.NOTHING_OS, MaterialVariant.TONAL, LiquidGlassVariant.CLEAR_GLASS, NothingVariant.DOT),
        )
        assertEquals(
            PureGDesignProfile.NOTHING_GLYPH,
            resolveDesignProfile(MenuThemeMode.NOTHING_OS, MaterialVariant.TONAL, LiquidGlassVariant.CLEAR_GLASS, NothingVariant.GLYPH),
        )
        assertEquals(
            PureGDesignProfile.NOTHING_MONO,
            resolveDesignProfile(MenuThemeMode.NOTHING_OS, MaterialVariant.TONAL, LiquidGlassVariant.CLEAR_GLASS, NothingVariant.MONO),
        )
    }

    @Test
    fun `resolveVisualScheme garante contraste Dia e Noite nos 9 perfis`() {
        for (profile in PureGDesignProfile.entries) {
            val day = resolveVisualScheme(profile, DayPeriod.DAY)
            val night = resolveVisualScheme(profile, DayPeriod.NIGHT)

            assertTrue("$profile DAY deve ter isDay = true", day.isDay)
            assertFalse("$profile NIGHT deve ter isDay = false", night.isDay)

            val daySheetLum = 0.2126f * day.sheetSurface.red + 0.7152f * day.sheetSurface.green + 0.0722f * day.sheetSurface.blue
            val dayTextLum = 0.2126f * day.onSurface.red + 0.7152f * day.onSurface.green + 0.0722f * day.onSurface.blue
            assertTrue("$profile DAY folha deve ser clara (lum=$daySheetLum)", daySheetLum > 0.65f)
            assertTrue("$profile DAY texto deve ser escuro (lum=$dayTextLum)", dayTextLum < 0.25f)

            val nightSheetLum = 0.2126f * night.sheetSurface.red + 0.7152f * night.sheetSurface.green + 0.0722f * night.sheetSurface.blue
            val nightTextLum = 0.2126f * night.onSurface.red + 0.7152f * night.onSurface.green + 0.0722f * night.onSurface.blue
            assertTrue("$profile NIGHT folha deve ser escura (lum=$nightSheetLum)", nightSheetLum < 0.25f)
            assertTrue("$profile NIGHT texto deve ser claro (lum=$nightTextLum)", nightTextLum > 0.65f)

            assertNotEquals("$profile activeAccent deve diferir ou contrastar em texto", day.activeAccent, day.onActiveAccent)
            assertNotEquals("$profile NIGHT activeAccent deve diferir de onActiveAccent", night.activeAccent, night.onActiveAccent)
        }
    }

    @Test
    fun `typographyForProfile garante familias e tamanhos legiveis em TV`() {
        for (profile in PureGDesignProfile.entries) {
            val typo = typographyForProfile(profile)
            assertTrue("$profile labelMedium >= 12sp", typo.labelMedium.fontSize.value >= 12f)
            assertTrue("$profile bodyMedium >= 12sp", typo.bodyMedium.fontSize.value >= 12f)
            assertEquals(PureGDesignProfile.entries.size, 9)
        }
    }

    @Test
    fun `estados D-Pad Selecionado vs Focado cumprem Regra 7 nos 9 perfis em Dia e Noite`() {
        for (profile in PureGDesignProfile.entries) {
            for (period in listOf(DayPeriod.DAY, DayPeriod.NIGHT)) {
                val scheme = resolveVisualScheme(profile, period)
                assertEquals(1f, scheme.selectedBorderWidth.value, 0.01f)
                assertEquals(2.5f, scheme.focusBorderWidth.value, 0.01f)
                assertEquals(1.04f, scheme.focusScale, 0.001f)
                assertNotEquals(
                    "$profile $period selecionado e focado têm de ser visualmente distintos",
                    scheme.itemSelectedBg,
                    scheme.itemFocusedBg,
                )
                assertNotEquals(
                    "$profile $period texto focado e fundo focado têm de contrastar",
                    scheme.itemFocusedText,
                    scheme.itemFocusedBg,
                )
            }
        }
    }
}
