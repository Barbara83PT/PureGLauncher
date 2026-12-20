package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaterialVariantAndPaletteTest {

    @Test
    fun `entries contem apenas a variante oficial TONAL`() {
        assertEquals(listOf(MaterialVariant.TONAL), MaterialVariant.entries)
    }

    @Test
    fun `fromStored migra variantes legadas e desconhecidas para TONAL sem erro`() {
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored("TONAL"))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored("tonal"))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored("EXPRESSIVE"))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored("expressive"))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored("OLED"))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored("oled"))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored(null))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored(""))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored("VARIANTE_DESCONHECIDA"))
    }

    @Test
    fun `paleta Tonal reproduz tokens oficiais Stitch em Dia e Noite`() {
        val tonalNight = resolveMaterialPalette(MaterialVariant.TONAL, DayPeriod.NIGHT)
        assertEquals(Color(0xFF131314), tonalNight.bgCanvas)
        assertEquals(Color(0xFF282A2C), tonalNight.surfaceCard)
        assertEquals(Color(0xFFE3E3E3), tonalNight.textPrimary)
        assertEquals(Color(0xFFA8C7FA), tonalNight.accentPrimary)
        assertEquals(Color(0xFF062E6F), tonalNight.accentOnPrimary)
        assertEquals(Color(0xFFFFFFFF), tonalNight.focusRingColor)
        assertEquals(16.dp, tonalNight.radiusCard)
        assertEquals(16.dp, tonalNight.radiusSection)
        assertEquals(16.dp, tonalNight.radiusTile)
        assertFalse(tonalNight.useActionGradientOnChipFocus)

        val tonalDay = resolveMaterialPalette(MaterialVariant.TONAL, DayPeriod.DAY)
        assertEquals(Color(0xFFF8F9FA), tonalDay.bgCanvas)
        assertEquals(Color(0xFFF0F4F9), tonalDay.surfaceCard)
        assertEquals(Color(0xFF1F1F1F), tonalDay.textPrimary)
        assertEquals(Color(0xFF0B57D0), tonalDay.accentPrimary)
        assertEquals(Color(0xFFFFFFFF), tonalDay.accentOnPrimary)
        assertEquals(Color(0xFF0B57D0), tonalDay.focusRingColor)
    }

    @Test
    fun `nascer e por do sol resolvem para acabamento noturno e dia e noite sao distintos`() {
        val day = resolveMaterialPalette(MaterialVariant.TONAL, DayPeriod.DAY)
        val night = resolveMaterialPalette(MaterialVariant.TONAL, DayPeriod.NIGHT)
        assertEquals(night, resolveMaterialPalette(MaterialVariant.TONAL, DayPeriod.SUNRISE))
        assertEquals(night, resolveMaterialPalette(MaterialVariant.TONAL, DayPeriod.SUNSET))
        assertFalse(day.isNight)
        assertTrue(night.isNight)
        assertNotEquals(day.bgCanvas, night.bgCanvas)
        assertNotEquals(day.textPrimary, night.textPrimary)
    }

    @Test
    fun `contraste wcag aa e garantido em cartoes e elementos focados de Material Tonal`() {
        listOf(DayPeriod.DAY, DayPeriod.NIGHT).forEach { period ->
            val p = resolveMaterialPalette(MaterialVariant.TONAL, period)
            val cardContrast = contrastRatio(p.textPrimary, p.surfaceCard)
            val focusCardContrast = contrastRatio(p.accentOnPrimary, p.focusBg)
            val focusChipContrast = contrastRatio(p.chipFocusContent, p.chipFocusBg)
            // Noite >= 7.0:1; Dia usa o canónico Google #0B57D0 com tinta branca (6.4:1 >= WCAG AA 4.5:1)
            val focusThreshold = if (period == DayPeriod.DAY) 4.5f else 7.0f
            assertTrue("TONAL $period card contrast=$cardContrast", cardContrast >= 7.0f)
            assertTrue("TONAL $period focus card contrast=$focusCardContrast", focusCardContrast >= focusThreshold)
            assertTrue("TONAL $period focus chip contrast=$focusChipContrast", focusChipContrast >= focusThreshold)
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
