package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeSpecTest {

    @Test
    fun `resolveDesignProfile mapeia os 3 temas finais`() {
        assertEquals(
            PureGDesignProfile.MATERIAL_TONAL,
            resolveDesignProfile(MenuThemeMode.GOOGLE_TV),
        )
        assertEquals(
            PureGDesignProfile.GLASS_CRISTAL,
            resolveDesignProfile(MenuThemeMode.LIQUID_GLASS),
        )
        assertEquals(
            PureGDesignProfile.NOTHING_DOT,
            resolveDesignProfile(MenuThemeMode.NOTHING_OS),
        )
    }

    @Test
    fun `resolveVisualScheme garante contraste Dia e Noite nos 3 perfis`() {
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
        assertEquals(3, PureGDesignProfile.entries.size)
        for (profile in PureGDesignProfile.entries) {
            val typo = typographyForProfile(profile)
            assertTrue("$profile labelMedium >= 12sp", typo.labelMedium.fontSize.value >= 12f)
            assertTrue("$profile bodyMedium >= 12sp", typo.bodyMedium.fontSize.value >= 12f)
        }
    }

    @Test
    fun `estados D-Pad Selecionado vs Focado cumprem Regra 7 nos 3 perfis em Dia e Noite`() {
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

    @Test
    fun `tokens Stitch exatos de Material Tonal, Glass Cristal e Nothing Dot estao alinhados`() {
        val matNight = resolveVisualScheme(PureGDesignProfile.MATERIAL_TONAL, DayPeriod.NIGHT)
        val matDay = resolveVisualScheme(PureGDesignProfile.MATERIAL_TONAL, DayPeriod.DAY)
        assertEquals(Color(0xFF131314), matNight.surface)
        assertEquals(Color(0xFFA8C7FA), matNight.itemFocusedBg)
        assertEquals(Color(0xFFFFFFFF), matNight.itemFocusedBorder)
        assertEquals(Color(0xFFF8F9FA), matDay.surface)
        assertEquals(Color(0xFF0B57D0), matDay.itemFocusedBg)
        assertEquals(Color(0xFF0B57D0), matDay.itemFocusedBorder)

        val glassNight = resolveVisualScheme(PureGDesignProfile.GLASS_CRISTAL, DayPeriod.NIGHT)
        val glassDay = resolveVisualScheme(PureGDesignProfile.GLASS_CRISTAL, DayPeriod.DAY)
        assertEquals(Color(0xFF101418), glassNight.surface)
        assertEquals(Color(0xFF7DD3FC), glassNight.itemFocusedBorder)
        assertEquals(Color(0xFF99CBFF), glassNight.primary)
        assertTrue(glassNight.glassTopSpecular.alpha > 0f)
        assertEquals(Color(0xFFF7F9FF), glassDay.surface)
        assertEquals(Color(0xFF191C20), glassDay.onSurface)
        assertEquals(Color(0xFF0284C7), glassDay.itemFocusedBorder)
        assertTrue(glassDay.glassTopSpecular.alpha > 0f)

        val nothingNight = resolveVisualScheme(PureGDesignProfile.NOTHING_DOT, DayPeriod.NIGHT)
        val nothingDay = resolveVisualScheme(PureGDesignProfile.NOTHING_DOT, DayPeriod.DAY)
        assertEquals(Color(0xFF0B0B0D), nothingNight.surface)
        assertEquals(Color(0xFFD71921), nothingNight.primary)
        assertEquals(Color(0xFFF4F4F6), nothingNight.itemFocusedBg)
        assertEquals(Color(0xFFF4F4F6), nothingNight.onSurface)
        assertEquals(Color(0xFFF2F2F4), nothingDay.surface)
        assertEquals(Color(0xFF111114), nothingDay.onSurface)
        assertEquals(Color(0xFF111114), nothingDay.itemFocusedBg)
    }
}
