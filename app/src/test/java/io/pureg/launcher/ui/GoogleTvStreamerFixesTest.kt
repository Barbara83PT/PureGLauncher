package io.pureg.launcher.ui

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.watchnext.ContinueWatchingItem
import io.pureg.launcher.feature.watchnext.ContinueWatchingSourceType
import io.pureg.launcher.feature.watchnext.TmdbResponseParser
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.ui.theme.GlassDayNightMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Testes unitários de regressão para as 7 correções da Google TV Streamer (Android 14, 1920x1080).
 */
class GoogleTvStreamerFixesTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `seletor Paisagem 16-9 vs Poster 2-3 persiste e resolve posterUrl com fallback`() {
        assertEquals(WatchNextCardFormat.LANDSCAPE, WatchNextCardFormat.fromStored(null))
        assertEquals(WatchNextCardFormat.LANDSCAPE, WatchNextCardFormat.fromStored("landscape"))
        assertEquals(WatchNextCardFormat.POSTER, WatchNextCardFormat.fromStored("poster"))

        assertEquals(
            "https://image.tmdb.org/t/p/w342/abc123.jpg",
            TmdbResponseParser.buildPosterW342Url("/abc123.jpg"),
        )

        val withPoster = ContinueWatchingItem(
            id = "1",
            source = ContinueWatchingSourceType.WATCH_NEXT,
            title = "Série Exemplo",
            packageName = "com.example.app",
            backdropUrl = "https://example.com/backdrop.jpg",
            posterUrl = "https://example.com/poster.jpg",
            fallbackImageUri = "https://example.com/fallback.jpg",
        )
        assertEquals("https://example.com/poster.jpg", withPoster.preferredPosterUrl)

        val withoutPoster = withPoster.copy(posterUrl = null)
        assertEquals("https://example.com/fallback.jpg", withoutPoster.preferredPosterUrl)
    }

    @Test
    fun `GlassDayNightMode resolve Dia Noite e Automatico corretamente em Glass Cristal`() {
        assertEquals(DayPeriod.DAY, GlassDayNightMode.AUTO.resolveDayPeriod(DayPeriod.DAY))
        assertEquals(DayPeriod.NIGHT, GlassDayNightMode.AUTO.resolveDayPeriod(DayPeriod.NIGHT))
        assertEquals(DayPeriod.DAY, GlassDayNightMode.DAY.resolveDayPeriod(DayPeriod.NIGHT))
        assertEquals(DayPeriod.NIGHT, GlassDayNightMode.NIGHT.resolveDayPeriod(DayPeriod.DAY))

        assertEquals(GlassDayNightMode.AUTO, GlassDayNightMode.fromStored(null))
        assertEquals(GlassDayNightMode.DAY, GlassDayNightMode.fromStored("DAY"))
        assertEquals(GlassDayNightMode.NIGHT, GlassDayNightMode.fromStored("NIGHT"))

        val glassMod = appFile("src/main/java/io/pureg/launcher/ui/glass/LiquidGlassModifier.kt").readText()
        assertTrue(
            "Cristal usa o perfil GLASS_CRISTAL no modificador de vidro",
            glassMod.contains("PureGDesignProfile.GLASS_CRISTAL"),
        )
    }

    @Test
    fun `Definicoes abrem com categoria ativa aberta e regra de foco vertical CIMA e aplicada`() {
        val settingsSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsScreen.kt").readText()
        val appearanceSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/AppearanceSettingsPane.kt").readText()
        val watchNextSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/settings/WatchNextSettingsPane.kt").readText()
        assertTrue(
            "A categoria inicial das Definições abre imediatamente no painel direito do Split-View",
            settingsSrc.contains("when (selectedCategory)") && settingsSrc.contains("SettingsSection.APPEARANCE -> AppearanceSettingsPane("),
        )
        assertTrue(
            "LocalSettingsTopBarFocusRequester deve ligar o topo do painel direito à barra superior",
            settingsSrc.contains("LocalSettingsTopBarFocusRequester provides topBarSettingsFocusRequester"),
        )
        assertTrue(
            "Seletor Dia/Noite/Automático deve estar presente em Aparência para Monocromo",
            appearanceSrc.contains("GlassDayNightMode.entries"),
        )
        assertTrue(
            "Seletor Paisagem/Póster deve estar presente em Continuar a Ver",
            watchNextSrc.contains("WatchNextCardFormat.entries"),
        )

        val appsSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/AppsScreen.kt").readText()
        assertTrue(
            "1.ª linha de Aplicações deve subir sempre para o filtro atualmente selecionado",
            appsSrc.contains("if (index < glassCols)") &&
                appsSrc.contains("firstFavoriteStripRequester") &&
                appsSrc.contains("selectedFilterFocusRequester"),
        )

        val dreamSrc = appFile("src/main/java/io/pureg/launcher/feature/screensaver/PureGDreamService.kt").readText()
        assertFalse(
            "PureGDreamService não deve aplicar ANTI_BURN_IN_OFFSETS com mexida de píxeis",
            dreamSrc.contains("ANTI_BURN_IN_OFFSETS"),
        )
        assertTrue(
            "PureGDreamService deve usar algarismos tabulares tnum no relógio",
            dreamSrc.contains("""fontFeatureSettings = "tnum""""),
        )
    }
}
