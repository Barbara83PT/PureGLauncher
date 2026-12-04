package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.ui.components.NothingDotMatrixGlyphs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NothingVariantAndPaletteTest {

    @Test
    fun `entries contem exatamente as 3 variantes Nothing e 3 densidades do prototipo`() {
        assertEquals(
            listOf(NothingVariant.DOT, NothingVariant.GLYPH, NothingVariant.MONO),
            NothingVariant.entries,
        )
        assertEquals(
            listOf(NothingDotDensity.FINE, NothingDotDensity.BALANCED, NothingDotDensity.COMPACT),
            NothingDotDensity.entries,
        )
    }

    @Test
    fun `fromStored reconhece variantes e densidades com fallback retrocompativel seguro`() {
        assertEquals(NothingVariant.DOT, NothingVariant.fromStored("dot"))
        assertEquals(NothingVariant.GLYPH, NothingVariant.fromStored("GLYPH"))
        assertEquals(NothingVariant.MONO, NothingVariant.fromStored("MoNo"))
        assertEquals(NothingVariant.DOT, NothingVariant.fromStored(null))
        assertEquals(NothingVariant.DOT, NothingVariant.fromStored("DESCONHECIDO"))

        assertEquals(NothingDotDensity.FINE, NothingDotDensity.fromStored("fine"))
        assertEquals(NothingDotDensity.BALANCED, NothingDotDensity.fromStored("BALANCED"))
        assertEquals(NothingDotDensity.COMPACT, NothingDotDensity.fromStored("compact"))
        assertEquals(NothingDotDensity.FINE, NothingDotDensity.fromStored(null))
        assertEquals(NothingDotDensity.FINE, NothingDotDensity.fromStored("INVALID"))
    }

    @Test
    fun `paletas das 3 variantes Nothing reproduzem tokens exatos do nothing-lab html`() {
        val dotNight = resolveNothingPalette(NothingVariant.DOT, DayPeriod.NIGHT)
        assertEquals(Color(0xFF000000), dotNight.bgCanvas)
        assertEquals(Color(0xFF111114), dotNight.surfaceCard)
        assertEquals(Color(0xFFD71921), dotNight.accentPrimary)
        assertEquals(Color(0xFFD71921), dotNight.clockDotColon)
        assertEquals(16.dp, dotNight.radiusCard)
        assertEquals(12.dp, dotNight.radiusSection)
        assertEquals(8.dp, dotNight.radiusChip)

        val dotDay = resolveNothingPalette(NothingVariant.DOT, DayPeriod.DAY)
        assertEquals(Color(0xFFF2F2EE), dotDay.bgCanvas)
        assertEquals(Color(0xFFFFFFFF), dotDay.surfaceCard)
        assertEquals(Color(0xFF09090B), dotDay.textPrimary)
        assertEquals(Color(0xFFD71921), dotDay.accentPrimary)
        assertEquals(Color(0xFF09090B), dotDay.badgeMobileBg)
        assertEquals(Color(0xFFFFFFFF), dotDay.badgeMobileFg)

        val glyphNight = resolveNothingPalette(NothingVariant.GLYPH, DayPeriod.NIGHT)
        assertEquals(Color(0xFF0A0C10), glyphNight.bgCanvas)
        assertEquals(Color(0xFF161A21), glyphNight.surfaceCard)
        assertEquals(Color(0xFFEDF2FF), glyphNight.accentPrimary)
        assertEquals(Color(0xFFFFFFFF), glyphNight.focusRingColor)
        assertTrue(glyphNight.useTechnicalGridPattern)

        val glyphDay = resolveNothingPalette(NothingVariant.GLYPH, DayPeriod.DAY)
        assertEquals(Color(0xFFE8ECEF), glyphDay.bgCanvas)
        assertEquals(Color(0xFF11141A), glyphDay.textPrimary)
        assertEquals(Color(0xFF161B24), glyphDay.accentPrimary)
        assertEquals(Color(0xFF11141A), glyphDay.focusRingColor)

        val monoNightInv = resolveNothingPalette(NothingVariant.MONO, DayPeriod.NIGHT, monoDirectInversion = true)
        assertEquals(Color(0xFF000000), monoNightInv.bgCanvas)
        assertEquals(Color(0xFFFFFFFF), monoNightInv.focusBg)
        assertEquals(Color(0xFF000000), monoNightInv.focusContent)

        val monoDayInv = resolveNothingPalette(NothingVariant.MONO, DayPeriod.DAY, monoDirectInversion = true)
        assertEquals(Color(0xFFFFFFFF), monoDayInv.bgCanvas)
        assertEquals(Color(0xFF0A0A0A), monoDayInv.focusBg)
        assertEquals(Color(0xFFFFFFFF), monoDayInv.focusContent)

        val monoNightNoInv = resolveNothingPalette(NothingVariant.MONO, DayPeriod.NIGHT, monoDirectInversion = false)
        assertEquals(Color(0xFF222222), monoNightNoInv.focusBg)
        assertEquals(Color(0xFFFFFFFF), monoNightNoInv.focusContent)

        val monoDayNoInv = resolveNothingPalette(NothingVariant.MONO, DayPeriod.DAY, monoDirectInversion = false)
        assertEquals(Color(0xFFE6E6E6), monoDayNoInv.focusBg)
        assertEquals(Color(0xFF0A0A0A), monoDayNoInv.focusContent)
    }

    @Test
    fun `twilight resolve para acabamento noturno e contraste wcag e garantido em cartoes foco e badge telemovel`() {
        val periods = listOf(DayPeriod.DAY, DayPeriod.NIGHT)
        NothingVariant.entries.forEach { variant ->
            val twilight = resolveNothingPalette(variant, DayPeriod.TWILIGHT)
            val night = resolveNothingPalette(variant, DayPeriod.NIGHT)
            assertEquals(night, twilight)
            assertNotEquals(resolveNothingPalette(variant, DayPeriod.DAY).bgCanvas, night.bgCanvas)

            periods.forEach { period ->
                listOf(true, false).forEach { invert ->
                    val p = resolveNothingPalette(variant, period, monoDirectInversion = invert)
                    val cardContrast = contrastRatio(p.textPrimary, p.surfaceCard)
                    val focusContrast = contrastRatio(p.focusContent, p.focusBg)
                    val mobileBadgeContrast = contrastRatio(p.badgeMobileFg, p.badgeMobileBg)
                    val mobileFocusedBadgeContrast = contrastRatio(p.badgeMobileFocusedFg, p.badgeMobileFocusedBg)
                    assertTrue("$variant $period card=$cardContrast", cardContrast >= 7.0f)
                    assertTrue("$variant $period invert=$invert focus=$focusContrast", focusContrast >= 7.0f)
                    assertTrue("$variant $period badge=$mobileBadgeContrast", mobileBadgeContrast >= 7.0f)
                    assertTrue("$variant $period badgeFocus=$mobileFocusedBadgeContrast", mobileFocusedBadgeContrast >= 7.0f)
                    assertFalse(variant == NothingVariant.MONO && p.accentPrimary == Color(0xFFD71921))
                }
            }
        }
    }

    @Test
    fun `relogio dot matrix 5x7 suporta todos os digitos e separa sufixo 12h`() {
        ('0'..'9').forEach { digit ->
            val grid = NothingDotMatrixGlyphs.glyphs[digit]
            assertEquals(7, grid?.size)
            assertTrue(grid!!.all { it.length == 5 })
        }
        assertEquals(7, NothingDotMatrixGlyphs.glyphs[':']?.size)
        assertEquals("14:32" to "", NothingDotMatrixGlyphs.splitTimeAndSuffix("14:32"))
        assertEquals("2:32" to "PM", NothingDotMatrixGlyphs.splitTimeAndSuffix("2:32 PM"))
    }

    private fun contrastRatio(first: Color, second: Color): Float {
        fun lin(c: Float): Float = if (c <= 0.04045f) {
            c / 12.92f
        } else {
            Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        }
        fun lum(color: Color): Float =
            0.2126f * lin(color.red) + 0.7152f * lin(color.green) + 0.0722f * lin(color.blue)
        val l1 = lum(first)
        val l2 = lum(second)
        return (maxOf(l1, l2) + 0.05f) / (minOf(l1, l2) + 0.05f)
    }
}
