package io.pureg.launcher.feature.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun `NowPlayingSourceLauncher prioriza launchIntent direto sobre sessionActivity`() {
        var directCalls = 0
        var sessionCalls = 0

        val launched = NowPlayingSourceLauncher.launch(
            hasPackageLaunchIntent = true,
            tryDirectLaunch = {
                directCalls += 1
                true
            },
            hasSessionActivity = true,
            trySessionActivityLaunch = {
                sessionCalls += 1
                true
            },
        )

        assertTrue(launched)
        assertEquals(1, directCalls)
        assertEquals("Não deve recorrer ao PendingIntent quando o lançamento direto teve sucesso", 0, sessionCalls)
    }

    @Test
    fun `NowPlayingSourceLauncher usa sessionActivity como fallback quando nao ha launchIntent ou falha`() {
        var sessionCalls = 0
        val fallbackNoIntent = NowPlayingSourceLauncher.launch(
            hasPackageLaunchIntent = false,
            tryDirectLaunch = { false },
            hasSessionActivity = true,
            trySessionActivityLaunch = {
                sessionCalls += 1
                true
            },
        )
        assertTrue(fallbackNoIntent)
        assertEquals(1, sessionCalls)

        val fallbackAfterFailure = NowPlayingSourceLauncher.launch(
            hasPackageLaunchIntent = true,
            tryDirectLaunch = { false },
            hasSessionActivity = true,
            trySessionActivityLaunch = {
                sessionCalls += 1
                true
            },
        )
        assertTrue(fallbackAfterFailure)
        assertEquals(2, sessionCalls)
    }

    @Test
    fun `NowPlayingSourceLauncher devolve false quando ambas as estrategias falham ou nao existem`() {
        val noneAvailable = NowPlayingSourceLauncher.launch(
            hasPackageLaunchIntent = false,
            tryDirectLaunch = { error("não deve invocar") },
            hasSessionActivity = false,
            trySessionActivityLaunch = { error("não deve invocar") },
        )
        assertFalse(noneAvailable)

        val bothFailed = NowPlayingSourceLauncher.launch(
            hasPackageLaunchIntent = true,
            tryDirectLaunch = { false },
            hasSessionActivity = true,
            trySessionActivityLaunch = { false },
        )
        assertFalse(bothFailed)
    }
}
