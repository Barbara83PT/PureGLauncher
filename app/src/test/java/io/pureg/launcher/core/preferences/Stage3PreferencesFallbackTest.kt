package io.pureg.launcher.core.preferences

import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.ui.theme.GlassDayNightMode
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
        assertEquals(GlassDayNightMode.AUTO, defaults.glassDayNightMode)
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
