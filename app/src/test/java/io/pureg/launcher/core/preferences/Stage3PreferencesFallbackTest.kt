package io.pureg.launcher.core.preferences

import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage3PreferencesFallbackTest {

    @Test
    fun `novas preferencias da Etapa 3 tem defaults retrocompativeis seguros`() {
        val defaults = LauncherPreferences()
        assertTrue(defaults.watchNextBackdropEdgeToEdge)
        assertTrue(defaults.tmdbEnrichmentEnabled)
        assertTrue(defaults.autoCheckUpdatesOnStartup)
        assertEquals(WatchNextCardFormat.LANDSCAPE, defaults.watchNextCardFormat)
        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, defaults.liquidGlassVariant)
        assertEquals(GlassDayNightMode.AUTO, defaults.glassDayNightMode)
    }

    @Test
    fun `LiquidGlassVariant fromStored aceita nomes legados, nomes visiveis pt-en e fallback seguro`() {
        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, LiquidGlassVariant.fromStored(null))
        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, LiquidGlassVariant.fromStored(""))
        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, LiquidGlassVariant.fromStored("MONOCHROME_ADAPTIVE"))
        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, LiquidGlassVariant.fromStored("Monocromo"))
        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, LiquidGlassVariant.fromStored("monochrome"))

        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("CLEAR_GLASS"))
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("Cristal"))
        assertEquals(LiquidGlassVariant.CLEAR_GLASS, LiquidGlassVariant.fromStored("crystal"))

        assertEquals(LiquidGlassVariant.OBSIDIAN_ORIGINAL, LiquidGlassVariant.fromStored("OBSIDIAN_ORIGINAL"))
        assertEquals(LiquidGlassVariant.OBSIDIAN_ORIGINAL, LiquidGlassVariant.fromStored("Prisma"))
        assertEquals(LiquidGlassVariant.OBSIDIAN_ORIGINAL, LiquidGlassVariant.fromStored("prism"))

        assertEquals(LiquidGlassVariant.MONOCHROME_ADAPTIVE, LiquidGlassVariant.fromStored("UNKNOWN_LEGACY"))
    }

    @Test
    fun `WatchNextCardFormat fromStored alterna entre paisagem e poster com fallback seguro`() {
        assertEquals(WatchNextCardFormat.LANDSCAPE, WatchNextCardFormat.fromStored(null))
        assertEquals(WatchNextCardFormat.LANDSCAPE, WatchNextCardFormat.fromStored("LANDSCAPE"))
        assertEquals(WatchNextCardFormat.POSTER, WatchNextCardFormat.fromStored("POSTER"))
        assertEquals(WatchNextCardFormat.POSTER, WatchNextCardFormat.fromStored("poster"))
        assertEquals(WatchNextCardFormat.LANDSCAPE, WatchNextCardFormat.fromStored("INVALID"))
    }
}
