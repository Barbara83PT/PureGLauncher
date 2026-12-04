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
    fun `entries contem exatamente as 3 variantes Material do prototipo`() {
        assertEquals(
            listOf(MaterialVariant.TONAL, MaterialVariant.EXPRESSIVE, MaterialVariant.OLED),
            MaterialVariant.entries,
        )
    }

    @Test
    fun `fromStored reconhece variantes independentemente de maiusculas e faz fallback seguro para TONAL`() {
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored("TONAL"))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored("tonal"))
        assertEquals(MaterialVariant.EXPRESSIVE, MaterialVariant.fromStored("EXPRESSIVE"))
        assertEquals(MaterialVariant.EXPRESSIVE, MaterialVariant.fromStored("expressive"))
        assertEquals(MaterialVariant.OLED, MaterialVariant.fromStored("OLED"))
        assertEquals(MaterialVariant.OLED, MaterialVariant.fromStored("oled"))

        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored(null))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored(""))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored("VARIANTE_DESCONHECIDA"))
    }

    @Test
    fun `paletas das 3 variantes reproduzem tokens exatos do material-lab html`() {
        val tonalNight = resolveMaterialPalette(MaterialVariant.TONAL, DayPeriod.NIGHT)
        assertEquals(Color(0xFF090C11), tonalNight.bgCanvas)
        assertEquals(Color(0xFF172031), tonalNight.surfaceCard)
        assertEquals(Color(0xFF8CA8FF), tonalNight.accentPrimary)
        assertEquals(20.dp, tonalNight.radiusCard)
        assertEquals(16.dp, tonalNight.radiusSection)
        assertEquals(18.dp, tonalNight.radiusTile)
        assertFalse(tonalNight.useActionGradientOnChipFocus)

        val tonalDay = resolveMaterialPalette(MaterialVariant.TONAL, DayPeriod.DAY)
        assertEquals(Color(0xFFEDF1F8), tonalDay.bgCanvas)
        assertEquals(Color(0xFFFFFFFF), tonalDay.surfaceCard)
        assertEquals(Color(0xFF0D1422), tonalDay.textPrimary)
        assertEquals(Color(0xFF3359D4), tonalDay.accentPrimary)

        val expNight = resolveMaterialPalette(MaterialVariant.EXPRESSIVE, DayPeriod.NIGHT)
        assertEquals(Color(0xFF0A0B14), expNight.bgCanvas)
        assertEquals(Color(0xFF191F38), expNight.surfaceCard)
        assertEquals(Color(0xFFF420A6), expNight.accentPrimary)
        assertEquals(28.dp, expNight.radiusCard)
        assertEquals(24.dp, expNight.radiusSection)
        assertEquals(26.dp, expNight.radiusTile)
        assertEquals(3.dp, expNight.focusRingWidth)
        assertTrue(expNight.useActionGradientOnChipFocus)

        val expDay = resolveMaterialPalette(MaterialVariant.EXPRESSIVE, DayPeriod.DAY)
        assertEquals(Color(0xFFF5EFFB), expDay.bgCanvas)
        assertEquals(Color(0xFF140B24), expDay.textPrimary)
        assertEquals(Color(0xFFD91490), expDay.accentPrimary)
        assertEquals(Color(0xFF4F118C), expDay.focusRingColor)

        val oledNight = resolveMaterialPalette(MaterialVariant.OLED, DayPeriod.NIGHT)
        assertEquals(Color(0xFF000000), oledNight.bgCanvas)
        assertEquals(Color(0xFF090C12), oledNight.surfaceCard)
        assertEquals(Color(0xFF3BB8CC), oledNight.accentPrimary)
        assertEquals(16.dp, oledNight.radiusCard)
        assertEquals(12.dp, oledNight.radiusSection)
        assertEquals(14.dp, oledNight.radiusTile)

        val oledDay = resolveMaterialPalette(MaterialVariant.OLED, DayPeriod.DAY)
        assertEquals(Color(0xFFFFFFFF), oledDay.bgCanvas)
        assertEquals(Color(0xFF090C11), oledDay.textPrimary)
        assertEquals(Color(0xFF090C11), oledDay.chipFocusBg)
        assertEquals(Color(0xFFFFFFFF), oledDay.chipFocusContent)
    }

    @Test
    fun `twilight resolve para acabamento noturno e dia e noite sao distintos`() {
        MaterialVariant.entries.forEach { variant ->
            val day = resolveMaterialPalette(variant, DayPeriod.DAY)
            val night = resolveMaterialPalette(variant, DayPeriod.NIGHT)
            val twilight = resolveMaterialPalette(variant, DayPeriod.TWILIGHT)
            assertEquals(night, twilight)
            assertFalse(day.isNight)
            assertTrue(night.isNight)
            assertNotEquals(day.bgCanvas, night.bgCanvas)
            assertNotEquals(day.textPrimary, night.textPrimary)
        }
    }

    @Test
    fun `contraste wcag aa e garantido em cartoes e elementos focados das 3 variantes`() {
        val periods = listOf(DayPeriod.DAY, DayPeriod.NIGHT)
        MaterialVariant.entries.forEach { variant ->
            periods.forEach { period ->
                val p = resolveMaterialPalette(variant, period)
                val cardContrast = contrastRatio(p.textPrimary, p.surfaceCard)
                val focusCardContrast = contrastRatio(p.textPrimary, p.focusBg)
                val focusChipContrast = contrastRatio(p.chipFocusContent, p.chipFocusBg)
                assertTrue("$variant $period card contrast=$cardContrast", cardContrast >= 7.0f)
                assertTrue("$variant $period focus card contrast=$focusCardContrast", focusCardContrast >= 7.0f)
                assertTrue("$variant $period focus chip contrast=$focusChipContrast", focusChipContrast >= 4.5f)
            }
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
