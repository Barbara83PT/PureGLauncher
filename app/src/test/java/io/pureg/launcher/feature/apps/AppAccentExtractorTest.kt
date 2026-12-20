package io.pureg.launcher.feature.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppAccentExtractorTest {

    @Test
    fun `array vazio ou sem croma devolve fallback legivel`() {
        val empty = AppAccentExtractor.extractDominantAccents(IntArray(0))
        assertEquals(AppAccentExtractor.DEFAULT_PRIMARY_ARGB, empty.primaryArgb)
        assertEquals(AppAccentExtractor.DEFAULT_SECONDARY_ARGB, empty.secondaryArgb)

        val grays = IntArray(64) { i ->
            if (i % 2 == 0) 0xFF101010.toInt() else 0xFFF2F2F2.toInt()
        }
        val neutral = AppAccentExtractor.extractDominantAccents(grays)
        assertEquals(AppAccentExtractor.DEFAULT_PRIMARY_ARGB, neutral.primaryArgb)
        assertEquals(AppAccentExtractor.DEFAULT_SECONDARY_ARGB, neutral.secondaryArgb)
    }

    @Test
    fun `extrai cores dominantes vibrantes ignorando fundo transparente ou preto`() {
        val pixels = IntArray(120) { i ->
            when {
                i < 50 -> 0x00000000 // transparente
                i < 80 -> 0xFF050505.toInt() // fundo escuro
                i < 105 -> 0xFFE50914.toInt() // vermelho dominante (ex. streaming)
                else -> 0xFF00C2FF.toInt() // azul secundario distinto
            }
        }

        val pair = AppAccentExtractor.extractDominantAccents(pixels)
        assertNotEquals(AppAccentExtractor.DEFAULT_PRIMARY_ARGB, pair.primaryArgb)

        val r = (pair.primaryArgb ushr 16) and 0xFF
        val g = (pair.primaryArgb ushr 8) and 0xFF
        val b = pair.primaryArgb and 0xFF
        assertTrue("Vermelho deve predominar na cor primaria ($r,$g,$b)", r > g && r > b)

        val secB = pair.secondaryArgb and 0xFF
        val secR = (pair.secondaryArgb ushr 16) and 0xFF
        assertTrue("Azul secundario deve ser mais forte no canal B ($secR,$secB)", secB >= secR)
    }

    @Test
    fun `cores escuras recebem elevacao minima de luminancia para leitura em TV`() {
        val darkBlue = IntArray(40) { 0xFF061B4A.toInt() }
        val pair = AppAccentExtractor.extractDominantAccents(darkBlue)
        val r = ((pair.primaryArgb ushr 16) and 0xFF) / 255f
        val g = ((pair.primaryArgb ushr 8) and 0xFF) / 255f
        val b = (pair.primaryArgb and 0xFF) / 255f
        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
        assertTrue("Luminancia elevada garante contorno visivel em fundo escuro (luma=$luma)", luma >= 0.45f)
    }
}
