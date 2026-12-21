package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NothingVariantAndPaletteTest {

    @Test
    fun `entries contem apenas a variante oficial DOT e 3 densidades`() {
        assertEquals(listOf(NothingVariant.DOT), NothingVariant.entries)
        assertEquals(
            listOf(NothingDotDensity.FINE, NothingDotDensity.BALANCED, NothingDotDensity.COMPACT),
            NothingDotDensity.entries,
        )
    }

    @Test
    fun `fromStored migra variantes legadas e densidades com fallback seguro`() {
        assertEquals(NothingVariant.DOT, NothingVariant.fromStored("dot"))
        assertEquals(NothingVariant.DOT, NothingVariant.fromStored("GLYPH"))
        assertEquals(NothingVariant.DOT, NothingVariant.fromStored("MoNo"))
        assertEquals(NothingVariant.DOT, NothingVariant.fromStored(null))
        assertEquals(NothingVariant.DOT, NothingVariant.fromStored("DESCONHECIDO"))

        assertEquals(NothingDotDensity.FINE, NothingDotDensity.fromStored("fine"))
        assertEquals(NothingDotDensity.BALANCED, NothingDotDensity.fromStored("BALANCED"))
        assertEquals(NothingDotDensity.COMPACT, NothingDotDensity.fromStored("compact"))
        assertEquals(NothingDotDensity.FINE, NothingDotDensity.fromStored(null))
        assertEquals(NothingDotDensity.FINE, NothingDotDensity.fromStored("INVALID"))
    }

    @Test
    fun `paleta Dot reproduz tokens oficiais Stitch em Dia e Noite`() {
        val dotNight = resolveNothingPalette(NothingVariant.DOT, DayPeriod.NIGHT)
        assertEquals(Color(0xFF0B0B0D), dotNight.bgCanvas)
        assertEquals(Color(0xFF1A1A1F), dotNight.surfaceCard)
        assertEquals(Color(0xFFF4F4F6), dotNight.textPrimary)
        assertEquals(Color(0xFFD71921), dotNight.accentPrimary)
        assertEquals(Color(0xFFD71921), dotNight.clockDotColon)
        // Foco D-Pad = bloco invertido monocromático (o vermelho fica reservado a indicadores pontuais).
        assertEquals(Color(0xFFF4F4F6), dotNight.focusBg)
        assertEquals(Color(0xFF0B0B0D), dotNight.focusContent)
        assertEquals(12.dp, dotNight.radiusCard)
        assertEquals(12.dp, dotNight.radiusSection)
        assertEquals(8.dp, dotNight.radiusChip)

        val dotDay = resolveNothingPalette(NothingVariant.DOT, DayPeriod.DAY)
        assertEquals(Color(0xFFF2F2F4), dotDay.bgCanvas)
        assertEquals(Color(0xFFFFFFFF), dotDay.surfaceCard)
        assertEquals(Color(0xFF111114), dotDay.textPrimary)
        assertEquals(Color(0xFFD71921), dotDay.accentPrimary)
        assertEquals(Color(0xFF111114), dotDay.focusBg)
        assertEquals(Color(0xFFF2F2F4), dotDay.focusContent)
        assertEquals(Color(0xFF111114), dotDay.badgeMobileBg)
        assertEquals(Color(0xFFFFFFFF), dotDay.badgeMobileFg)
        assertEquals(Color(0xFFF2F2F4), dotDay.badgeMobileFocusedBg)
        assertEquals(Color(0xFF111114), dotDay.badgeMobileFocusedFg)
        assertEquals(Color(0xFFF2F2F4), dotDay.badgeMobileFocusedBorder)
        assertEquals(Color(0xFF5A5A62), dotDay.textMuted)
        assertTrue(
            "Contraste textMuted Nothing Dia sobre surfaceCard esperado >= 4.5",
            contrastRatio(dotDay.textMuted, dotDay.surfaceCard) >= 4.5f,
        )
    }

    @Test
    fun `nascer e por do sol resolvem para acabamento noturno e contraste wcag e garantido em cartoes foco e badge telemovel`() {
        val night = resolveNothingPalette(NothingVariant.DOT, DayPeriod.NIGHT)
        assertEquals(night, resolveNothingPalette(NothingVariant.DOT, DayPeriod.SUNRISE))
        assertEquals(night, resolveNothingPalette(NothingVariant.DOT, DayPeriod.SUNSET))
        assertNotEquals(resolveNothingPalette(NothingVariant.DOT, DayPeriod.DAY).bgCanvas, night.bgCanvas)

        listOf(DayPeriod.DAY, DayPeriod.NIGHT).forEach { period ->
            val p = resolveNothingPalette(NothingVariant.DOT, period)
            val cardContrast = contrastRatio(p.textPrimary, p.surfaceCard)
            val focusContrast = contrastRatio(p.focusContent, p.focusBg)
            val mobileBadgeContrast = contrastRatio(p.badgeMobileFg, p.badgeMobileBg)
            val mobileFocusedBadgeContrast = contrastRatio(p.badgeMobileFocusedFg, p.badgeMobileFocusedBg)
            assertTrue("DOT $period card=$cardContrast", cardContrast >= 7.0f)
            assertTrue("DOT $period focus=$focusContrast", focusContrast >= 4.5f)
            assertTrue("DOT $period badge=$mobileBadgeContrast", mobileBadgeContrast >= 7.0f)
            assertTrue("DOT $period badgeFocus=$mobileFocusedBadgeContrast", mobileFocusedBadgeContrast >= 7.0f)
        }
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
