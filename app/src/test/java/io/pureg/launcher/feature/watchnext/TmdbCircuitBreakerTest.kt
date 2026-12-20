package io.pureg.launcher.feature.watchnext

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * Testes do circuit-breaker TMDB ([ALTO-06]):
 * - HTTP 401/403 interrompe imediatamente após o 1.º pedido (0 fallback en-US e 0 tempestade no lote POSTER);
 * - Rearme automático quando o utilizador altera/guarda um novo token;
 * - Respeito por cooldown em HTTP 429.
 */
class TmdbCircuitBreakerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun sampleItem(idx: Int): ContinueWatchingItem = ContinueWatchingItem(
        id = "item-$idx",
        source = ContinueWatchingSourceType.WATCH_NEXT,
        title = "Filme Exemplo $idx",
        packageName = "com.example.stream",
        appLabel = "App Exemplo",
        tmdbId = 1000 + idx,
        mediaType = "movie",
    )

    @Test
    fun `http 401 dispara apenas 1 pedido num lote de 18 itens e rearma ao mudar token`() = runTest {
        val requests = AtomicInteger(0)
        val cacheFile = File(tempFolder.root, "tmdb_401_cache.json")
        val badToken = "<TOKEN_DE_TESTE>_invalido"
        val validToken = "<TOKEN_DE_TESTE>_valido"

        val client = TmdbEnrichmentClient.withTypedHttp(
            diskCache = TmdbDiskCache(cacheFile),
            httpGetResult = { url, token ->
                requests.incrementAndGet()
                if (token == badToken) {
                    TmdbHttpResult.Unauthorized(401)
                } else if (url.contains("/images")) {
                    TmdbHttpResult.Success("""{"logos":[{"file_path":"/logo.png"}]}""")
                } else {
                    TmdbHttpResult.Success(
                        """{"id":1001,"overview":"Sinopse exemplo","vote_average":8.1,"backdrop_path":"/bg.jpg","poster_path":"/poster.jpg","release_date":"2025-01-01","genres":[{"name":"Sci-Fi"}]}""",
                    )
                }
            },
        )

        // Lote de 18 itens com token inválido em pt-PT: sem circuit-breaker faria 36 pedidos!
        for (i in 1..18) {
            val out = client.enrichItem(sampleItem(i), badToken, "pt-PT")
            assertNull(out.posterUrl)
        }

        assertEquals(
            "Circuit-breaker 401 deve abortar após exatamente 1 pedido HTTP",
            1,
            requests.get(),
        )
        assertTrue(client.isAuthCircuitOpen(badToken))
        assertFalse(client.isAuthCircuitOpen(validToken))

        // Novo token rearma automaticamente o circuit-breaker
        val enriched = client.enrichItem(sampleItem(1), validToken, "pt-PT")
        assertNotNull(enriched.posterUrl)
        assertEquals("https://image.tmdb.org/t/p/w342/poster.jpg", enriched.posterUrl)
        assertEquals("https://image.tmdb.org/t/p/w1280/bg.jpg", enriched.backdropUrl)
        assertFalse(client.isAuthCircuitOpen(validToken))
        assertEquals(3, requests.get()) // 1 (401 anterior) + 1 (details) + 1 (images)
    }

    @Test
    fun `http 403 tambem abre o circuit-breaker de imediato`() = runTest {
        val requests = AtomicInteger(0)
        val cacheFile = File(tempFolder.root, "tmdb_403_cache.json")
        val revokedToken = "<TOKEN_DE_TESTE>_revogado"

        val client = TmdbEnrichmentClient.withTypedHttp(
            diskCache = TmdbDiskCache(cacheFile),
            httpGetResult = { _, _ ->
                requests.incrementAndGet()
                TmdbHttpResult.Unauthorized(403)
            },
        )

        client.enrichItem(sampleItem(1), revokedToken, "pt-PT")
        client.enrichItem(sampleItem(2), revokedToken, "pt-PT")
        assertEquals(1, requests.get())
        assertTrue(client.isAuthCircuitOpen(revokedToken))

        client.resetAuthCircuit()
        assertFalse(client.isAuthCircuitOpen(revokedToken))
    }

    @Test
    fun `http 429 aplica cooldown e volta a tentar depois de expirar`() = runTest {
        var fakeNow = 10_000L
        val requests = AtomicInteger(0)
        val cacheFile = File(tempFolder.root, "tmdb_429_cache.json")
        val token = "<TOKEN_DE_TESTE>_rate_limit"

        val client = TmdbEnrichmentClient.withTypedHttp(
            diskCache = TmdbDiskCache(cacheFile),
            httpGetResult = { _, _ ->
                val n = requests.incrementAndGet()
                if (n == 1) {
                    TmdbHttpResult.RateLimited(retryAfterSeconds = 30L)
                } else {
                    TmdbHttpResult.Success("""{"id":1001,"poster_path":"/ok.jpg","backdrop_path":"/ok_bg.jpg"}""")
                }
            },
            nowProvider = { fakeNow },
        )

        client.enrichItem(sampleItem(1), token, "en-US")
        // Durante a janela de 30s não faz novos pedidos
        fakeNow += 15_000L
        client.enrichItem(sampleItem(2), token, "en-US")
        assertEquals(1, requests.get())

        // Depois de expirar o cooldown, volta a pedir
        fakeNow += 20_000L
        val recovered = client.enrichItem(sampleItem(2), token, "en-US")
        assertEquals("https://image.tmdb.org/t/p/w342/ok.jpg", recovered.posterUrl)
        assertTrue(requests.get() >= 2)
    }
}
