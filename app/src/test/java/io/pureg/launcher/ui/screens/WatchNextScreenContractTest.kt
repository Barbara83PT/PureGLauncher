package io.pureg.launcher.ui.screens

import io.pureg.launcher.feature.watchnext.ContinueWatchingItem
import io.pureg.launcher.feature.watchnext.ContinueWatchingSourceType
import io.pureg.launcher.feature.watchnext.TmdbPosterBatchPlanner
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.feature.watchnext.WatchNextOrigin
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.watchnext.WatchNextServiceShelf
import io.pureg.launcher.ui.theme.PureGDesignProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WatchNextScreenContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `WatchNextScreen implementa os 3 perfis finais e remove titulo duplicado e loop TMDB`() {
        val src = appFile("src/main/java/io/pureg/launcher/ui/screens/WatchNextScreen.kt").readText()
        assertEquals(3, PureGDesignProfile.entries.size)
        for (profile in PureGDesignProfile.entries) {
            assertTrue(
                "WatchNextScreen tem de mapear o perfil ${profile.name}",
                src.contains("PureGDesignProfile.${profile.name}"),
            )
        }
        assertTrue(src.contains("ContinueWatchingHeroBackdrop("))
        assertTrue(src.contains("MaterialWatchNextContent("))
        assertTrue(src.contains("ContinueWatchingHeroLogic.shouldShowHeroBackdrop("))
        assertTrue(src.contains("WatchNextPanoramicCard"))
        assertTrue(src.contains("NothingWatchNextContent("))
        assertFalse(src.contains("WatchNextNothingMonoCard"))
        assertFalse(src.contains("WatchNextGlyphQueueCard"))
        assertFalse(src.contains("GlyphCircularProgressRing"))
        assertTrue(src.contains("scheme.focusBorderWidth"))
        assertTrue(src.contains("scheme.selectedBorderWidth"))
        assertTrue(src.contains("scheme.focusScale"))
        assertFalse(
            "WatchNextScreen não deve usar LazyRow para filas estreitas após Regra 8",
            src.contains("LazyRow("),
        )
        // Fase 4: sem pílula de título duplicada nem orquestração TMDB em LaunchedEffect na UI
        val headerBlock = src
            .substringAfter("// 1. Cabeçalho fixo")
            .substringBefore("// 2. Conteúdo principal")
        assertFalse(
            "Pílula duplicada com R.string.watch_next_title deve ser removida do cabeçalho",
            headerBlock.contains("watch_next_title"),
        )
        assertTrue("Consome posters do ViewModel via uiState", src.contains("uiState.watchNextPosterUrls"))
        assertFalse("Sem mutableStateOf para lotes TMDB na UI", src.contains("var enrichedPosterUrls by remember"))
    }

    @Test
    fun `TmdbPosterBatchPlanner deduplica por primeiros 18 IDs e preenche URLs conhecidas`() {
        val programs = (1..25).map { idx ->
            WatchNextProgramItem(
                id = "prog_$idx",
                packageName = "pkg.stream",
                appLabel = "Stream",
                title = "Title $idx",
                episodeTitle = null,
                seasonNumber = null,
                episodeNumber = null,
                posterUri = null,
                intentUri = null,
                progressFraction = null,
                lastEngagementMillis = 1000L + idx,
                origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
            )
        }
        val shelf = WatchNextServiceShelf(
            packageName = "pkg.stream",
            appLabel = "Stream",
            activityName = "",
            items = programs,
        )
        val sigA = TmdbPosterBatchPlanner.buildBatchSignature(
            cardFormat = WatchNextCardFormat.POSTER,
            shelves = listOf(shelf),
            token = "tok1",
            enabled = true,
        )
        val sigB = TmdbPosterBatchPlanner.buildBatchSignature(
            cardFormat = WatchNextCardFormat.POSTER,
            shelves = listOf(shelf.copy(items = programs.take(18))),
            token = "tok1",
            enabled = true,
        )
        assertEquals(18, sigA.programIds.size)
        assertEquals("Alterações após o 18.º item não reiniciam o lote", sigA, sigB)

        val sigLandscape = TmdbPosterBatchPlanner.buildBatchSignature(
            cardFormat = WatchNextCardFormat.LANDSCAPE,
            shelves = listOf(shelf),
            token = "tok1",
            enabled = true,
        )
        assertEquals(18, sigLandscape.programIds.size)
        assertNotEquals(sigA, sigLandscape)

        val knownCw = ContinueWatchingItem(
            id = "prog_2",
            packageName = "pkg.stream",
            title = "Title 2",
            backdropUrl = "https://img/b2.jpg",
            posterUrl = "https://img/p2.jpg",
            source = ContinueWatchingSourceType.WATCH_NEXT,
        )
        val knownLandscape = TmdbPosterBatchPlanner.collectKnownPosterUrls(
            shelves = listOf(shelf),
            continueWatchingItems = listOf(knownCw),
            existing = emptyMap(),
            cardFormat = WatchNextCardFormat.LANDSCAPE,
        )
        assertEquals("https://img/b2.jpg", knownLandscape["prog_2"])
        val known = TmdbPosterBatchPlanner.collectKnownPosterUrls(
            shelves = listOf(shelf),
            continueWatchingItems = listOf(knownCw),
            existing = mapOf("prog_1" to "https://img/p1.jpg"),
        )
        assertEquals("https://img/p1.jpg", known["prog_1"])
        assertEquals("https://img/p2.jpg", known["prog_2"])

        val missing = TmdbPosterBatchPlanner.selectMissingPrograms(
            shelves = listOf(shelf),
            continueWatchingItems = listOf(knownCw),
            knownUrls = known,
        )
        assertEquals(16, missing.size)
        assertFalse(missing.any { it.first.id == "prog_1" || it.first.id == "prog_2" })
    }
}
