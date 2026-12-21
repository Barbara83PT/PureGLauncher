package io.pureg.launcher.feature.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

/**
 * Testes de concorrência, cache de labels e proteção de memória para [NowPlayingSyncCoordinator] ([ALTO-01]).
 */
class NowPlayingSyncCoordinatorTest {

    @Test
    fun `runSerialized impede execucoes concorrentes em 25 chamadas paralelas`() = runBlocking {
        val coordinator = NowPlayingSyncCoordinator { it }
        val activeCount = AtomicInteger(0)
        val maxConcurrent = AtomicInteger(0)
        val completed = AtomicInteger(0)

        val jobs = (1..25).map {
            async(Dispatchers.Default) {
                coordinator.runSerialized {
                    val now = activeCount.incrementAndGet()
                    maxConcurrent.accumulateAndGet(now, ::maxOf)
                    delay(2L)
                    completed.incrementAndGet()
                    activeCount.decrementAndGet()
                }
            }
        }
        jobs.awaitAll()

        assertEquals(25, completed.get())
        assertEquals("Execução concorrente detetada no NowPlayingSyncCoordinator", 1, maxConcurrent.get())
    }

    @Test
    fun `cache de labels evita consultas repetidas ao PackageManager`() {
        val lookups = AtomicInteger(0)
        val coordinator = NowPlayingSyncCoordinator { pkg ->
            lookups.incrementAndGet()
            "App $pkg"
        }

        repeat(10) {
            assertEquals("App com.example.music", coordinator.resolveCachedLabel("com.example.music"))
        }
        assertEquals(1, lookups.get())

        coordinator.clearLabelCache()
        assertEquals("App com.example.music", coordinator.resolveCachedLabel("com.example.music"))
        assertEquals(2, lookups.get())
    }

    @Test
    fun `computeDownscaledDimensions respeita limite 96px low-RAM e 128px padrao preservando proporcao`() {
        assertEquals(96 to 54, NowPlayingSyncCoordinator.computeDownscaledDimensions(1920, 1080, 96))
        assertEquals(128 to 128, NowPlayingSyncCoordinator.computeDownscaledDimensions(512, 512, 128))
        assertEquals(64 to 64, NowPlayingSyncCoordinator.computeDownscaledDimensions(64, 64, 96))
        assertNull(NowPlayingSyncCoordinator.computeDownscaledDimensions(0, 100, 96))
        assertNull(NowPlayingSyncCoordinator.computeDownscaledDimensions(100, -1, 96))
    }

    @Test
    fun `ScaledArtworkCache reutiliza instancia para mesma chave e invalida ao mudar metadados ou generationId`() {
        val cache = ScaledArtworkCache<String>()
        val computations = AtomicInteger(0)
        val key1 = ArtworkCacheKey(
            packageName = "com.spotify.tv.android",
            title = "Track A",
            artist = "Artist A",
            generationId = 10,
            maxSizePx = 128,
        )

        val first = cache.getOrCompute(key1) { "bmp_${computations.incrementAndGet()}" }
        val second = cache.getOrCompute(key1) { "bmp_${computations.incrementAndGet()}" }
        assertEquals("bmp_1", first)
        assertEquals("bmp_1", second)
        assertEquals(1, computations.get())

        val changedGen = cache.getOrCompute(key1.copy(generationId = 11)) { "bmp_${computations.incrementAndGet()}" }
        assertEquals("bmp_2", changedGen)
        assertEquals(2, computations.get())

        val changedTrack = cache.getOrCompute(key1.copy(title = "Track B", generationId = 11)) {
            "bmp_${computations.incrementAndGet()}"
        }
        assertEquals("bmp_3", changedTrack)
        assertEquals(3, computations.get())

        cache.clear()
        val afterClear = cache.getOrCompute(key1.copy(title = "Track B", generationId = 11)) {
            "bmp_${computations.incrementAndGet()}"
        }
        assertEquals("bmp_4", afterClear)
        assertEquals(4, computations.get())
    }
}
