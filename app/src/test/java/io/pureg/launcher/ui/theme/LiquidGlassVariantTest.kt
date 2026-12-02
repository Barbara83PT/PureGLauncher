package io.pureg.launcher.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class LiquidGlassVariantTest {

    @Test
    fun `fromStored reconhece a variante implementada independentemente de maiusculas`() {
        assertEquals(
            LiquidGlassVariant.MONOCHROME_ADAPTIVE,
            LiquidGlassVariant.fromStored("MONOCHROME_ADAPTIVE"),
        )
        assertEquals(
            LiquidGlassVariant.MONOCHROME_ADAPTIVE,
            LiquidGlassVariant.fromStored("monochrome_adaptive"),
        )
    }

    @Test
    fun `fromStored devolve a variante por omissao para null, vazio e desconhecidos`() {
        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, LiquidGlassVariant.fromStored(null))
        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, LiquidGlassVariant.fromStored(""))
        assertEquals(
            LiquidGlassVariant.MONOCHROME_ADAPTIVE,
            LiquidGlassVariant.fromStored("VARIANTE_FUTURA"),
        )
    }

    @Test
    fun `storedValue e estavel para persistencia no DataStore`() {
        LiquidGlassVariant.entries.forEach { variant ->
            assertEquals(variant, LiquidGlassVariant.fromStored(variant.storedValue))
        }
    }

    @Test
    fun `entries registam exatamente as 3 variantes de vidro (fase 3 de 3)`() {
        assertEquals(
            listOf(
                LiquidGlassVariant.MONOCHROME_ADAPTIVE,
                LiquidGlassVariant.CLEAR_GLASS,
                LiquidGlassVariant.OBSIDIAN_ORIGINAL,
            ),
            LiquidGlassVariant.entries,
        )
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("CLEAR_GLASS"))
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("clear_glass"))
        assertEquals(
            LiquidGlassVariant.OBSIDIAN_ORIGINAL,
            LiquidGlassVariant.fromStored("OBSIDIAN_ORIGINAL"),
        )
        assertEquals(
            LiquidGlassVariant.OBSIDIAN_ORIGINAL,
            LiquidGlassVariant.fromStored("obsidian_original"),
        )
    }

    @Test
    fun `a arquitetura suporta novas variantes sem quebrar o fallback`() {
        // Estrutura pronta para a 3.ª variante: entries itera automaticamente
        // e fromStored mantém o fallback para a primeira variante.
        assertNotEquals(0, LiquidGlassVariant.entries.size)
        assertEquals(
            LiquidGlassVariant.entries.first(),
            LiquidGlassVariant.fromStored("qualquer-coisa"),
        )
    }
}
