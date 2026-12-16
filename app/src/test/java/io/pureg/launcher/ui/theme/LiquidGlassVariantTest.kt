package io.pureg.launcher.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class LiquidGlassVariantTest {

    @Test
    fun `entries contem apenas a variante oficial CLEAR_GLASS`() {
        assertEquals(listOf(LiquidGlassVariant.CLEAR_GLASS), LiquidGlassVariant.entries)
    }

    @Test
    fun `fromStored migra variantes antigas, null, vazio e desconhecidos para CLEAR_GLASS`() {
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("CLEAR_GLASS"))
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("clear_glass"))
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("MONOCHROME_ADAPTIVE"))
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("monochrome_adaptive"))
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("OBSIDIAN_ORIGINAL"))
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("obsidian_original"))
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored(null))
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored(""))
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("VARIANTE_FUTURA"))
    }

    @Test
    fun `storedValue e estavel para persistencia no DataStore`() {
        LiquidGlassVariant.entries.forEach { variant ->
            assertEquals(variant, LiquidGlassVariant.fromStored(variant.storedValue))
        }
    }
}
