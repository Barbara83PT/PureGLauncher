package io.pureg.launcher.feature.watchnext

import io.pureg.launcher.ui.SimklManualSyncState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SimklManualSyncTest {

    private fun tempCache(): SimklDiskCache {
        val dir = Files.createTempDirectory("simkl_sync_test").toFile()
        dir.deleteOnExit()
        return SimklDiskCache(File(dir, "simkl_cache.json"))
    }

    @Test
    fun `syncItemsWithOutcome devolve MissingClientId quando clientId esta vazio`() = runBlocking {
        val source = SimklContinueWatchingSource(
            diskCache = tempCache(),
            clientIdProvider = { "" },
            accessTokenProvider = { "<TOKEN_DE_TESTE>" },
            httpGet = { _, _ -> error("Nao deve efetuar chamadas HTTP") },
        )

        val outcome = source.syncItemsWithOutcome(forceRefresh = true)
        assertEquals(SimklSyncOutcome.MissingClientId, outcome)
    }

    @Test
    fun `syncItemsWithOutcome devolve NotConnected quando token esta vazio`() = runBlocking {
        val source = SimklContinueWatchingSource(
            diskCache = tempCache(),
            clientIdProvider = { "client-teste" },
            accessTokenProvider = { "" },
            httpGet = { _, _ -> error("Nao deve efetuar chamadas HTTP") },
        )

        val outcome = source.syncItemsWithOutcome(forceRefresh = true)
        assertEquals(SimklSyncOutcome.NotConnected, outcome)
    }

    @Test
    fun `syncItemsWithOutcome com forceRefresh devolve Success e ignora short-circuit da cache`() = runBlocking {
        var calls = 0
        val source = SimklContinueWatchingSource(
            diskCache = tempCache(),
            clientIdProvider = { "client-teste" },
            accessTokenProvider = { "<TOKEN_DE_TESTE>" },
            httpGet = { url, _ ->
                calls++
                if (url.contains("/sync/activities")) {
                    SimklHttpResponse(code = 200, body = """{"all":"2026-12-04T20:00:00Z"}""")
                } else {
                    SimklHttpResponse(
                        code = 200,
                        body = """
                            {
                              "movies": [
                                {
                                  "status": "watching",
                                  "movie": {
                                    "title": "Filme Exemplo",
                                    "year": 2025,
                                    "ids": { "simkl": 101, "tmdb": 555 }
                                  }
                                }
                              ]
                            }
                        """.trimIndent(),
                    )
                }
            },
        )

        val first = source.syncItemsWithOutcome(forceRefresh = false)
        assertTrue(first is SimklSyncOutcome.Success)
        assertEquals(1, (first as SimklSyncOutcome.Success).items.size)
        assertEquals(2, calls)

        // Com forceRefresh = true, deve voltar a chamar /sync/activities e /sync/all-items mesmo com o mesmo timestamp
        val forced = source.syncItemsWithOutcome(forceRefresh = true)
        assertTrue(forced is SimklSyncOutcome.Success)
        assertEquals(1, (forced as SimklSyncOutcome.Success).items.size)
        assertEquals(4, calls)
    }

    @Test
    fun `syncItemsWithOutcome devolve NetworkError em falha HTTP`() = runBlocking {
        val source = SimklContinueWatchingSource(
            diskCache = tempCache(),
            clientIdProvider = { "client-teste" },
            accessTokenProvider = { "<TOKEN_DE_TESTE>" },
            httpGet = { _, _ -> SimklHttpResponse(code = 503, body = null) },
        )

        val outcome = source.syncItemsWithOutcome(forceRefresh = true)
        assertTrue(outcome is SimklSyncOutcome.NetworkError)
        assertEquals(503, (outcome as SimklSyncOutcome.NetworkError).httpCode)
    }

    @Test
    fun `SimklManualSyncState representa todos os estados do ciclo de sincronizacao manual`() {
        val states: List<SimklManualSyncState> = listOf(
            SimklManualSyncState.Idle,
            SimklManualSyncState.Syncing,
            SimklManualSyncState.Success(itemCount = 3, syncedAtMillis = 1234L),
            SimklManualSyncState.NotConnected,
            SimklManualSyncState.MissingClientId,
            SimklManualSyncState.Error(httpCode = 500, detail = "Server"),
        )
        assertEquals(6, states.size)
        assertEquals(3, (states[2] as SimklManualSyncState.Success).itemCount)
        assertEquals(500, (states[5] as SimklManualSyncState.Error).httpCode)
    }
}
