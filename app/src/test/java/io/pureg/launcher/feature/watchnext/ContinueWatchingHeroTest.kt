package io.pureg.launcher.feature.watchnext

import io.pureg.launcher.ui.components.ContinueWatchingHeroLogic
import coil3.size.Size
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class ContinueWatchingHeroTest {

    @Test
    fun watchNextProgram_mapsToContinueWatchingItem_withProgressAndEpisode() {
        val program = WatchNextProgramItem(
            id = "wn-1",
            packageName = "com.example.stream",
            appLabel = "StreamTV",
            title = "Odisseia Espacial (2024)",
            episodeTitle = "O Regresso",
            seasonNumber = "2",
            episodeNumber = "5",
            posterUri = "https://example.com/poster.jpg",
            intentUri = "intent://play/1#Intent;end",
            progressFraction = 0.64f,
            lastEngagementMillis = 123456L,
            origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
        )

        val item = program.toContinueWatchingItem()

        assertEquals("wn-1", item.id)
        assertEquals(ContinueWatchingSourceType.WATCH_NEXT, item.source)
        assertEquals("T2 · E5 · O Regresso", item.subtitle)
        assertEquals(2024, item.releaseYear)
        assertEquals(64, item.progressPercent)
        assertEquals("https://example.com/poster.jpg", item.fallbackImageUri)
        assertEquals("intent://play/1#Intent;end", item.playbackIntentUri)
        assertEquals("https://example.com/poster.jpg", item.preferredHeroBackdropUrl)
    }

    @Test
    fun tmdbParser_alwaysUsesW1280Backdrop_neverOriginal() {
        val backdropUrl = TmdbResponseParser.buildBackdropW1280Url("/abc123.jpg")
        val logoUrl = TmdbResponseParser.buildLogoW500Url("/logo.png")

        assertEquals("https://image.tmdb.org/t/p/w1280/abc123.jpg", backdropUrl)
        assertFalse(backdropUrl!!.contains("/original/"))
        assertEquals("https://image.tmdb.org/t/p/w500/logo.png", logoUrl)
    }

    @Test
    fun tmdbClient_withoutToken_returnsOriginalItemWithoutNetworkCalls() = runBlocking {
        val tempDir = createTempDirectory("tmdb_test_empty").toFile()
        try {
            var networkCalled = false
            val client = TmdbEnrichmentClient(
                diskCache = TmdbDiskCache(File(tempDir, "cache.json")),
                httpGet = { _, _ ->
                    networkCalled = true
                    null
                },
            )
            val base = ContinueWatchingItem(
                id = "1",
                source = ContinueWatchingSourceType.WATCH_NEXT,
                title = "Filme Teste",
                packageName = "pkg",
                fallbackImageUri = "content://fallback",
            )

            val result = client.enrichItem(base, readAccessToken = "   ", languageTag = "pt-PT")

            assertFalse(networkCalled)
            assertEquals(base, result)
            assertEquals("content://fallback", result.preferredHeroBackdropUrl)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun tmdbClient_cachesEnrichedMetadataAcrossCalls() = runBlocking {
        val tempDir = createTempDirectory("tmdb_test_cache").toFile()
        try {
            var httpCalls = 0
            val client = TmdbEnrichmentClient(
                diskCache = TmdbDiskCache(File(tempDir, "cache.json")),
                httpGet = { url, _ ->
                    httpCalls++
                    when {
                        url.contains("/search/multi") -> """
                            {"results":[{"id":42,"media_type":"movie","release_date":"2023-05-01","vote_average":8.2,"overview":"Sinopse","backdrop_path":"/bd.jpg"}]}
                        """.trimIndent()
                        url.contains("/images") -> """
                            {"logos":[{"file_path":"/lg.png"}]}
                        """.trimIndent()
                        else -> """
                            {"id":42,"vote_average":8.4,"overview":"Sinopse detalhada","backdrop_path":"/bd2.jpg","genres":[{"name":"Ficção"},{"name":"Ação"}]}
                        """.trimIndent()
                    }
                },
                nowProvider = { 1_000_000L },
            )
            val base = ContinueWatchingItem(
                id = "42",
                source = ContinueWatchingSourceType.WATCH_NEXT,
                title = "Duna",
                releaseYear = 2023,
                packageName = "pkg",
            )

            val first = client.enrichItem(base, readAccessToken = "token-teste", languageTag = "pt-PT")
            val callsAfterFirst = httpCalls
            val second = client.enrichItem(base, readAccessToken = "token-teste", languageTag = "pt-PT")

            assertEquals(3, callsAfterFirst)
            assertEquals(callsAfterFirst, httpCalls)
            assertEquals("https://image.tmdb.org/t/p/w1280/bd2.jpg", first.backdropUrl)
            assertEquals("https://image.tmdb.org/t/p/w500/lg.png", first.logoUrl)
            assertEquals(listOf("Ficção", "Ação"), first.genres)
            assertEquals(first, second)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun heroLogic_respectsUltraLightAndHeroToggleAndDebounce() {
        val item = ContinueWatchingItem(
            id = "1",
            source = ContinueWatchingSourceType.WATCH_NEXT,
            title = "Teste",
            packageName = "pkg",
            backdropUrl = "https://image.tmdb.org/t/p/w1280/a.jpg",
        )

        // Auditoria A1: debounce curto (180-220 ms) para rajadas rápidas de D-Pad.
        assertTrue(ContinueWatchingHeroLogic.FOCUS_DEBOUNCE_MS in 180L..220L)
        assertTrue(ContinueWatchingHeroLogic.shouldShowHeroBackdrop(true, false, item))
        assertEquals(
            "https://image.tmdb.org/t/p/w1280/a.jpg",
            ContinueWatchingHeroLogic.resolveBackdropUrl(true, false, item),
        )
        assertFalse(ContinueWatchingHeroLogic.shouldShowHeroBackdrop(true, true, item))
        assertNull(ContinueWatchingHeroLogic.resolveBackdropUrl(true, true, item))
        assertFalse(ContinueWatchingHeroLogic.shouldShowHeroBackdrop(false, false, item))
        assertNull(ContinueWatchingHeroLogic.resolveBackdropUrl(false, false, item))
    }

    @Test
    fun heroLogic_backdropRequestSize_isCappedAt1080p() {
        // Auditoria A1: o pedido Coil do backdrop nunca descodifica acima de 1080p.
        val defaultSize = ContinueWatchingHeroLogic.backdropRequestSize()
        assertEquals(Size(1920, 1080), defaultSize)

        val oversized = ContinueWatchingHeroLogic.backdropRequestSize(
            screenWidthPx = 3840,
            screenHeightPx = 2160,
        )
        assertEquals(Size(1920, 1080), oversized)

        val small = ContinueWatchingHeroLogic.backdropRequestSize(
            screenWidthPx = 1280,
            screenHeightPx = 720,
        )
        assertEquals(Size(1280, 720), small)
    }
}
