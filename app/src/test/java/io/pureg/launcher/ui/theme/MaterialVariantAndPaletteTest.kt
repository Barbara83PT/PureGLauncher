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
        assertEquals(Color(0xFF0F141B), tonalNight.bgCanvas)
        assertEquals(Color(0xFF1B2027), tonalNight.surfaceCard)
        assertEquals(Color(0xFFDEE2EC), tonalNight.textPrimary)
        assertEquals(Color(0xFF87D1EB), tonalNight.accentPrimary)
        assertEquals(Color(0xFF003543), tonalNight.accentOnPrimary)
        assertEquals(Color(0xFFF9FDFF), tonalNight.focusRingColor)
        assertEquals(16.dp, tonalNight.radiusCard)
        assertEquals(16.dp, tonalNight.radiusSection)
        assertEquals(16.dp, tonalNight.radiusTile)
        assertFalse(tonalNight.useActionGradientOnChipFocus)

        val tonalDay = resolveMaterialPalette(MaterialVariant.TONAL, DayPeriod.DAY)
        assertEquals(Color(0xFFF8F9FF), tonalDay.bgCanvas)
        assertEquals(Color(0xFFEAEEF8), tonalDay.surfaceCard)
        assertEquals(Color(0xFF171C23), tonalDay.textPrimary)
        assertEquals(Color(0xFF004C5D), tonalDay.accentPrimary)
        assertEquals(Color(0xFFFFFFFF), tonalDay.accentOnPrimary)
        assertEquals(Color(0xFF003543), tonalDay.focusRingColor)
    }

    @Test
    fun `twilight resolve para acabamento noturno e dia e noite sao distintos`() {
        val day = resolveMaterialPalette(MaterialVariant.TONAL, DayPeriod.DAY)
        val night = resolveMaterialPalette(MaterialVariant.TONAL, DayPeriod.NIGHT)
        val twilight = resolveMaterialPalette(MaterialVariant.TONAL, DayPeriod.TWILIGHT)
        assertEquals(night, twilight)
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
            assertTrue("TONAL $period card contrast=$cardContrast", cardContrast >= 7.0f)
            assertTrue("TONAL $period focus card contrast=$focusCardContrast", focusCardContrast >= 7.0f)
            assertTrue("TONAL $period focus chip contrast=$focusChipContrast", focusChipContrast >= 7.0f)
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
