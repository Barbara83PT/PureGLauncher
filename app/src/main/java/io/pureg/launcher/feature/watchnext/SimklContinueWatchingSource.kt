package io.pureg.launcher.feature.watchnext

import android.content.Context
import java.io.File

/**
 * Resultado explícito da sincronização manual/automática com o Simkl.
 */
sealed interface SimklSyncOutcome {
    data class Success(val items: List<ContinueWatchingItem>) : SimklSyncOutcome
    data object NotConnected : SimklSyncOutcome
    data object MissingClientId : SimklSyncOutcome
    data class NetworkError(val httpCode: Int? = null, val detail: String? = null) : SimklSyncOutcome
}

/**
 * Implementação Fase 2 da interface [ContinueWatchingSource] para Simkl.
 * Verifica `/sync/activities` antes de descarregar listas completas e mantém cache local leve.
 */
class SimklContinueWatchingSource(
    private val diskCache: SimklDiskCache,
    private val clientIdProvider: () -> String,
    private val accessTokenProvider: () -> String,
    private val appVersionProvider: () -> String = { "0.0.21" },
    private val httpGet: suspend (url: String, headers: Map<String, String>) -> SimklHttpResponse =
        SimklPinAuthClient::defaultSimklGet,
) : ContinueWatchingSource {

    constructor(
        context: Context,
        clientIdProvider: () -> String,
        accessTokenProvider: () -> String,
        appVersionProvider: () -> String = { "0.0.21" },
    ) : this(
        diskCache = SimklDiskCache(File(context.cacheDir, "simkl_watching_cache.json")),
        clientIdProvider = clientIdProvider,
        accessTokenProvider = accessTokenProvider,
        appVersionProvider = appVersionProvider,
    )

    override val sourceType: ContinueWatchingSourceType = ContinueWatchingSourceType.SIMKL

    fun loadCachedItems(): List<ContinueWatchingItem> {
        if (accessTokenProvider().isBlank()) return emptyList()
        return diskCache.readSync().items
    }

    suspend fun clearCache() {
        diskCache.clear()
    }

    override suspend fun loadItems(): List<ContinueWatchingItem> = syncItems(forceRefresh = false)

    suspend fun syncItems(forceRefresh: Boolean = false): List<ContinueWatchingItem> {
        return when (val outcome = syncItemsWithOutcome(forceRefresh = forceRefresh)) {
            is SimklSyncOutcome.Success -> outcome.items
            SimklSyncOutcome.NotConnected,
            SimklSyncOutcome.MissingClientId -> emptyList()
            is SimklSyncOutcome.NetworkError -> loadCachedItems()
        }
    }

    suspend fun syncItemsWithOutcome(forceRefresh: Boolean = false): SimklSyncOutcome {
        val clientId = clientIdProvider().trim()
        val token = accessTokenProvider().trim()
        if (clientId.isEmpty()) return SimklSyncOutcome.MissingClientId
        if (token.isEmpty()) return SimklSyncOutcome.NotConnected

        val appVersion = appVersionProvider()
        val headers = mapOf(
            "Authorization" to "Bearer $token",
            "simkl-api-key" to clientId,
        )
        val cached = diskCache.readSync()

        // Fase 1: verificar /sync/activities
        val activitiesUrl = SimklApiUrl.buildUrl(
            baseUrl = "https://api.simkl.com/sync/activities",
            clientId = clientId,
            appVersion = appVersion,
        )
        val activitiesResp = try {
            httpGet(activitiesUrl, headers)
        } catch (c: kotlinx.coroutines.CancellationException) {
            throw c
        } catch (exc: Exception) {
            return SimklSyncOutcome.NetworkError(detail = exc.javaClass.simpleName)
        }
        val newAllTimestamp = if (activitiesResp.code in 200..299 && !activitiesResp.body.isNullOrBlank()) {
            SimklParser.parseActivitySignature(activitiesResp.body).orEmpty()
        } else {
            return SimklSyncOutcome.NetworkError(
                httpCode = activitiesResp.code.takeIf { it > 0 },
            )
        }

        val savedTimestamp = cached.activitySignature
        if (!forceRefresh &&
            newAllTimestamp.isNotEmpty() &&
            newAllTimestamp == savedTimestamp &&
            cached.items.isNotEmpty()
        ) {
            return SimklSyncOutcome.Success(cached.items)
        }

        // Fase 2: chamada única a /sync/all-items (incremental com date_from quando já existe timestamp guardado)
        val extraParams = buildMap {
            put("extended", "full")
            if (!forceRefresh && savedTimestamp.isNotEmpty()) {
                put("date_from", savedTimestamp)
            }
        }
        val itemsUrl = SimklApiUrl.buildUrl(
            baseUrl = "https://api.simkl.com/sync/all-items",
            clientId = clientId,
            appVersion = appVersion,
            extraParams = extraParams,
        )
        val itemsResp = try {
            httpGet(itemsUrl, headers)
        } catch (c: kotlinx.coroutines.CancellationException) {
            throw c
        } catch (exc: Exception) {
            return SimklSyncOutcome.NetworkError(detail = exc.javaClass.simpleName)
        }
        if (itemsResp.code !in 200..299 || itemsResp.body.isNullOrBlank()) {
            return SimklSyncOutcome.NetworkError(
                httpCode = itemsResp.code.takeIf { it > 0 },
            )
        }

        val mergedItems = if (!forceRefresh && savedTimestamp.isNotEmpty()) {
            SimklParser.mergeIncremental(cached.items, itemsResp.body)
        } else {
            SimklParser.parseWatchingItems(itemsResp.body)
        }

        // Só guarda o novo timestamp `all` depois de persistir a cache atualizada
        diskCache.write(
            SimklCachedSnapshot(
                activitySignature = newAllTimestamp,
                items = mergedItems,
            ),
        )
        return SimklSyncOutcome.Success(mergedItems)
    }
}
