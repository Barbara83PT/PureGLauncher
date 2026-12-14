package io.pureg.launcher.feature.watchnext

import android.content.Context
import android.util.Log
import io.pureg.launcher.core.network.BoundedHttpReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant

data class SimklPinCode(
    val userCode: String,
    val verificationUrl: String,
    val verificationUriComplete: String?,
    val deviceCode: String,
    val expiresInSeconds: Int,
    val intervalSeconds: Int,
)

/** Erro tipado da ligação Simkl: distingue config em falta de falha HTTP/parse. */
sealed interface SimklAuthError {
    /** `BuildConfig.SIMKL_CLIENT_ID` vazio neste APK (nunca deve acontecer nos flavors oficiais). */
    data object ClientIdMissing : SimklAuthError

    /** Pedido devolveu HTTP não-2xx. [code] é -1 quando nem houve resposta de rede. */
    data class Http(val code: Int, val detail: String?) : SimklAuthError

    /** Resposta 2xx sem os campos esperados. */
    data class Malformed(val detail: String?) : SimklAuthError
}

data class SimklDeviceAuthorization(
    val pinCode: SimklPinCode?,
    val error: SimklAuthError?,
) {
    val isSuccess: Boolean get() = pinCode != null
}

sealed interface SimklPinPollResult {
    data object Pending : SimklPinPollResult

    /** `slow_down`: o servidor pede para aumentar o intervalo de polling. */
    data class SlowDown(val intervalSeconds: Int) : SimklPinPollResult
    data class Authorized(val accessToken: String) : SimklPinPollResult
    data object Expired : SimklPinPollResult
    data class Error(val message: String) : SimklPinPollResult
}

data class SimklCachedSnapshot(
    val activitySignature: String = "",
    val items: List<ContinueWatchingItem> = emptyList(),
)

/**
 * Construtor oficial de URLs Simkl com parâmetros obrigatórios de identificação:
 * `client_id`, `app-name` e `app-version`.
 */
object SimklApiUrl {
    const val APP_NAME = "PureG Launcher"

    fun buildUrl(
        baseUrl: String,
        clientId: String,
        appVersion: String,
        extraParams: Map<String, String> = emptyMap(),
    ): String {
        val separator = if ('?' in baseUrl) '&' else '?'
        val sb = StringBuilder(baseUrl).append(separator)
        sb.append("client_id=").append(URLEncoder.encode(clientId.trim(), "UTF-8"))
        sb.append("&app-name=").append(URLEncoder.encode(APP_NAME, "UTF-8"))
        sb.append("&app-version=").append(URLEncoder.encode(appVersion.trim(), "UTF-8"))
        extraParams.forEach { (key, value) ->
            sb.append('&')
                .append(URLEncoder.encode(key, "UTF-8"))
                .append('=')
                .append(URLEncoder.encode(value, "UTF-8"))
        }
        return sb.toString()
    }
}

/**
 * Parser 100% puro para respostas da API Simkl (OAuth2 Device Code, Activities e Watching).
 *
 * O Simkl passou a expor o fluxo OAuth 2.0 Device Authorization (`POST /oauth2/device` e
 * `POST /oauth2/token`); o antigo `GET /oauth/pin` devolve agora HTTP 400 com
 * `"This client_id is an OAuth 2.0 app: use POST /oauth2/device instead of /oauth/pin"`.
 */
object SimklParser {
    const val TAG = "PureGSimkl"

    /** Campos devolvidos por `POST /oauth2/device`. */
    fun parseDeviceAuthorization(json: String): SimklPinCode? {
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val userCode = obj.optString("user_code").trim()
        val deviceCode = obj.optString("device_code").trim()
        if (userCode.isEmpty() || deviceCode.isEmpty()) return null
        val verificationUrl = obj.optString("verification_uri").trim()
            .ifEmpty { obj.optString("verification_url").trim() }
            .ifEmpty { "https://simkl.com/pin" }
        val verificationComplete = obj.optString("verification_uri_complete").trim()
            .takeIf { it.isNotEmpty() }
        val expiresIn = obj.optInt("expires_in", 900).coerceAtLeast(30)
        val interval = obj.optInt("interval", 5).coerceAtLeast(3)
        return SimklPinCode(
            userCode = userCode,
            verificationUrl = verificationUrl,
            verificationUriComplete = verificationComplete,
            deviceCode = deviceCode,
            expiresInSeconds = expiresIn,
            intervalSeconds = interval,
        )
    }

    /** Compatibilidade: o fluxo OAuth2 devolve os mesmos campos essenciais. */
    fun parsePinCode(json: String): SimklPinCode? = parseDeviceAuthorization(json)

    /**
     * Interpreta `POST /oauth2/token`.
     *
     * Códigos relevantes do RFC 8628: `authorization_pending` (continuar a sondar),
     * `slow_down` (aumentar o intervalo em 5 s), `expired_token` / `access_denied`.
     */
    fun parseToken(json: String, httpCode: Int): SimklPinPollResult {
        val obj = runCatching { JSONObject(json) }.getOrNull()
        val accessToken = obj?.optString("access_token")?.trim().orEmpty()
        if (accessToken.isNotEmpty()) {
            return SimklPinPollResult.Authorized(accessToken)
        }
        val errorCode = obj?.optString("error")?.trim()?.lowercase().orEmpty()
        val errorDescription = obj?.optString("error_description")?.trim().orEmpty()
        val legacyMessage = obj?.optString("message")?.trim().orEmpty()

        when (errorCode) {
            "authorization_pending" -> return SimklPinPollResult.Pending
            "slow_down" -> {
                val serverInterval = obj?.optInt("interval", 0) ?: 0
                return SimklPinPollResult.SlowDown(
                    intervalSeconds = if (serverInterval > 0) serverInterval else 5,
                )
            }
            "expired_token", "access_denied", "invalid_grant" -> return SimklPinPollResult.Expired
        }

        if (httpCode == 404 || httpCode == 410) return SimklPinPollResult.Expired

        // Fluxo legado (`/oauth/pin`) com `result: OK|KO`.
        val resultStr = obj?.optString("result")?.trim()?.lowercase().orEmpty()
        if (resultStr == "ko" && legacyMessage.contains("expired", ignoreCase = true)) {
            return SimklPinPollResult.Expired
        }
        if (resultStr == "ko" || legacyMessage.contains("pending", ignoreCase = true)) {
            return SimklPinPollResult.Pending
        }

        val detail = errorDescription.ifEmpty { legacyMessage }.ifEmpty { errorCode }
        return if (httpCode in 200..299 && detail.isEmpty()) {
            SimklPinPollResult.Pending
        } else {
            SimklPinPollResult.Error(
                if (detail.isEmpty()) "HTTP $httpCode" else "HTTP $httpCode · $detail",
            )
        }
    }

    /** Compatibilidade com o fluxo legado (200 = pending). */
    fun parsePinPoll(json: String, httpCode: Int = 200): SimklPinPollResult =
        parseToken(json, httpCode)

    /** Cabeçalho de autenticação das chamadas pós-login (endpoints `sync`). */
    fun authorizationHeaders(clientId: String, accessToken: String): Map<String, String> = mapOf(
        "Authorization" to "Bearer $accessToken",
        "simkl-api-key" to clientId,
    )

    /**
     * Extrai o timestamp global `all` devolvido por `/sync/activities`.
     */
    fun parseActivitySignature(json: String): String? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val allTs = root.optString("all").trim()
        if (allTs.isNotEmpty() && allTs != "null") return allTs
        val movies = root.optJSONObject("movies")
        val shows = root.optJSONObject("shows")
        val anime = root.optJSONObject("anime")
        val parts = listOf(
            movies?.optString("watching").orEmpty().ifEmpty { movies?.optString("all").orEmpty() },
            shows?.optString("watching").orEmpty().ifEmpty { shows?.optString("all").orEmpty() },
            anime?.optString("watching").orEmpty().ifEmpty { anime?.optString("all").orEmpty() },
        )
        return parts.joinToString("|").takeIf { it.replace("|", "").isNotEmpty() }
    }

    /**
     * Faz parse de itens de `/sync/all-items` e devolve tanto os itens em curso (`watching`)
     * como os IDs dos itens que mudaram para outro estado (para remoção incremental da cache).
     */
    fun parseIncrementalDelta(json: String): Pair<List<ContinueWatchingItem>, Set<String>> {
        val root = runCatching { JSONObject(json) }.getOrNull()
            ?: return emptyList<ContinueWatchingItem>() to emptySet()
        val upserts = mutableListOf<ContinueWatchingItem>()
        val removals = mutableSetOf<String>()

        fun processArray(arr: JSONArray?, mediaType: String) {
            if (arr == null) return
            for (i in 0 until arr.length()) {
                val entry = arr.optJSONObject(i) ?: continue
                val status = entry.optString("status").trim().lowercase()
                val parsed = parseEntry(entry, mediaType = mediaType) ?: continue
                if (status.isEmpty() || status == "watching") {
                    upserts.add(parsed)
                } else {
                    removals.add(parsed.id)
                }
            }
        }

        processArray(root.optJSONArray("movies"), "movie")
        processArray(root.optJSONArray("shows"), "show")
        processArray(root.optJSONArray("anime"), "anime")

        return upserts.sortedByDescending { it.lastEngagementMillis } to removals
    }

    fun mergeIncremental(
        cachedItems: List<ContinueWatchingItem>,
        deltaJson: String,
    ): List<ContinueWatchingItem> {
        val (upserts, removals) = parseIncrementalDelta(deltaJson)
        val byId = LinkedHashMap<String, ContinueWatchingItem>()
        cachedItems.forEach { item ->
            if (item.id !in removals) {
                byId[item.id] = item
            }
        }
        upserts.forEach { item ->
            byId[item.id] = item
        }
        return byId.values.sortedByDescending { it.lastEngagementMillis }
    }

    fun parseWatchingItems(json: String): List<ContinueWatchingItem> {
        return parseIncrementalDelta(json).first
    }

    private fun parseEntry(entry: JSONObject?, mediaType: String): ContinueWatchingItem? {
        entry ?: return null
        val mediaObj = when (mediaType) {
            "movie" -> entry.optJSONObject("movie")
            "anime" -> entry.optJSONObject("anime") ?: entry.optJSONObject("show")
            else -> entry.optJSONObject("show")
        } ?: return null

        val title = mediaObj.optString("title").trim()
        if (title.isEmpty()) return null

        val year = mediaObj.optInt("year", -1).takeIf { it in 1900..2100 }
        val ids = mediaObj.optJSONObject("ids")
        val simklId = ids?.optLong("simkl", -1L)?.takeIf { it > 0L }
        val tmdbId = ids?.optInt("tmdb", -1)?.takeIf { it > 0 }
            ?: ids?.optString("tmdb")?.trim()?.toIntOrNull()?.takeIf { it > 0 }
        val imdbId = ids?.optString("imdb")?.trim()?.takeIf { it.isNotEmpty() && it != "null" }

        val episodeInfo = entry.optString("next_to_watch").trim().takeIf { it.isNotEmpty() && it != "null" }
            ?: entry.optString("last_watched").trim().takeIf { it.isNotEmpty() && it != "null" }

        val watchedCount = entry.optInt("watched_episodes_count", 0)
        val totalCount = entry.optInt("total_episodes_count", 0)
        val progressPercent = if (totalCount > 0 && watchedCount > 0) {
            ((watchedCount * 100f) / totalCount).toInt().coerceIn(1, 99)
        } else {
            null
        }

        val lastWatchedAt = entry.optString("last_watched_at").trim()
        val engagementMillis = runCatching {
            if (lastWatchedAt.isNotEmpty()) Instant.parse(lastWatchedAt).toEpochMilli() else 0L
        }.getOrDefault(0L)

        val posterId = mediaObj.optString("poster").trim().takeIf { it.isNotEmpty() && it != "null" }
        val posterUrl = posterId?.let { "https://simkl.in/posters/${it}_m.jpg" }
        val itemId = "simkl:${mediaType}:${simklId ?: tmdbId ?: title.lowercase()}"
        return ContinueWatchingItem(
            id = itemId,
            source = ContinueWatchingSourceType.SIMKL,
            title = title,
            subtitle = episodeInfo,
            releaseYear = year,
            progressPercent = progressPercent,
            packageName = "",
            appLabel = "Simkl",
            tmdbId = tmdbId,
            imdbId = imdbId,
            simklId = simklId,
            mediaType = mediaType,
            posterUrl = posterUrl,
            lastEngagementMillis = engagementMillis,
        )
    }

    /** Registo de diagnóstico sem expor tokens (só código HTTP + corpo de erro truncado). */
    fun logHttpFailure(step: String, code: Int, body: String?) {
        val safeBody = body.orEmpty()
            .replace(Regex("(?i)(access_token|device_code|refresh_token)\"?\\s*:\\s*\"[^\"]*\""), "$1:[REDACTED]")
            .take(240)
        // runCatching: em testes JVM (sem android.util.Log) o stub lança; o log é best-effort.
        runCatching { Log.w(TAG, "$step falhou · HTTP $code · $safeBody") }
    }

    /** Log seguro (best-effort) usado pelo cliente de autenticação. */
    fun logWarning(message: String) {
        runCatching { Log.w(TAG, message) }
    }
}

/**
 * Cache persistente leve em disco para arranque instantâneo de itens Simkl.
 */
class SimklDiskCache(
    private val cacheFile: File,
) {
    private val mutex = Mutex()

    /**
     * Memória da última leitura (inclui lista vazia válida): evita reler/parsear o disco
     * a cada emissão do combine do VM. Invalida por assinatura (mtime+comprimento) e
     * explicitamente em [write]/[clear].
     */
    @Volatile
    private var memorySnapshot: SimklCachedSnapshot? = null

    @Volatile
    private var memorySignature: String? = null

    private fun fileSignature(): String = runCatching {
        if (!cacheFile.exists()) "absent" else "${cacheFile.lastModified()}:${cacheFile.length()}"
    }.getOrDefault("absent")

    fun readSync(): SimklCachedSnapshot {
        val sig = fileSignature()
        memorySnapshot?.let { cached ->
            if (memorySignature == sig) return cached
        }
        val snapshot = readFromDisk()
        memorySnapshot = snapshot
        memorySignature = sig
        return snapshot
    }

    private fun readFromDisk(): SimklCachedSnapshot {
        if (!cacheFile.exists()) return SimklCachedSnapshot()
        // Leitura limitada: ficheiro de cache corrupto/enorme nunca entra inteiro em RAM.
        if (runCatching { cacheFile.length() }.getOrDefault(0L) > MAX_CACHE_BYTES) {
            return SimklCachedSnapshot()
        }
        return runCatching {
            val root = JSONObject(cacheFile.readText())
            val sig = root.optString("activitySignature").orEmpty()
            val arr = root.optJSONArray("items") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    if (title.isEmpty()) continue
                    add(
                        ContinueWatchingItem(
                            id = obj.optString("id"),
                            source = ContinueWatchingSourceType.SIMKL,
                            title = title,
                            subtitle = obj.optString("subtitle").takeIf { it.isNotBlank() },
                            releaseYear = obj.optInt("releaseYear", -1).takeIf { it > 0 },
                            progressPercent = obj.optInt("progressPercent", -1).takeIf { it > 0 },
                            packageName = "",
                            appLabel = "Simkl",
                            tmdbId = obj.optInt("tmdbId", -1).takeIf { it > 0 },
                            imdbId = obj.optString("imdbId").takeIf { it.isNotBlank() },
                            simklId = obj.optLong("simklId", -1L).takeIf { it > 0L },
                            mediaType = obj.optString("mediaType").takeIf { it.isNotBlank() },
                            posterUrl = obj.optString("posterUrl").takeIf { it.isNotBlank() },
                            lastEngagementMillis = obj.optLong("lastEngagementMillis", 0L),
                        ),
                    )
                }
            }
            SimklCachedSnapshot(activitySignature = sig, items = list)
        }.getOrDefault(SimklCachedSnapshot())
    }

    suspend fun write(snapshot: SimklCachedSnapshot) = mutex.withLock {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            val arr = JSONArray()
            snapshot.items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        item.subtitle?.let { put("subtitle", it) }
                        item.releaseYear?.let { put("releaseYear", it) }
                        item.progressPercent?.let { put("progressPercent", it) }
                        item.tmdbId?.let { put("tmdbId", it) }
                        item.imdbId?.let { put("imdbId", it) }
                        item.simklId?.let { put("simklId", it) }
                        item.mediaType?.let { put("mediaType", it) }
                        item.posterUrl?.let { put("posterUrl", it) }
                        put("lastEngagementMillis", item.lastEngagementMillis)
                    },
                )
            }
            val root = JSONObject().apply {
                put("activitySignature", snapshot.activitySignature)
                put("items", arr)
            }
            cacheFile.writeText(root.toString())
            // Memória passa a refletir disco (evita releitura no próximo readSync).
            memorySnapshot = snapshot
            memorySignature = fileSignature()
        }
    }

    suspend fun clear() = mutex.withLock {
        runCatching {
            if (cacheFile.exists()) cacheFile.delete()
        }
        memorySnapshot = null
        memorySignature = null
    }

    companion object {
        /** Teto do ficheiro de cache em disco (2 MB): acima disto, ignora o conteúdo. */
        private const val MAX_CACHE_BYTES: Long = 2L * 1024L * 1024L
    }
}

data class SimklHttpResponse(
    val code: Int,
    val body: String?,
)

/** Pedido POST com corpo JSON já serializado. */
data class SimklHttpPost(
    val url: String,
    val jsonBody: String,
    val headers: Map<String, String> = emptyMap(),
)

/**
 * Cliente OAuth2 Device Authorization do Simkl para TV (sem WebView, 100% comando D-Pad).
 *
 * Fluxo (RFC 8628), confirmado contra a API real:
 * 1. `POST https://api.simkl.com/oauth2/device` com `client_id`, `app-name` e `app-version`
 *    no URL e `client_id` no corpo JSON → `device_code`, `user_code`, `verification_uri`.
 * 2. `POST https://api.simkl.com/oauth2/token` com `client_id`, `device_code` e
 *    `grant_type=urn:ietf:params:oauth:grant-type:device_code` → `access_token` ou
 *    `authorization_pending` / `slow_down`.
 */
class SimklPinAuthClient(
    private val appVersionProvider: () -> String = { "0.0.23" },
    private val httpGet: suspend (url: String, headers: Map<String, String>) -> SimklHttpResponse =
        ::defaultSimklGet,
    private val httpPost: suspend (request: SimklHttpPost) -> SimklHttpResponse =
        ::defaultSimklPost,
) {
    /**
     * Pede a autorização de dispositivo. Nunca lança: devolve sempre
     * [SimklDeviceAuthorization], com [SimklDeviceAuthorization.error] preenchido em falha.
     */
    suspend fun requestDeviceAuthorization(clientId: String): SimklDeviceAuthorization {
        val cleanId = clientId.trim()
        if (cleanId.isEmpty()) {
            SimklParser.logWarning("SIMKL_CLIENT_ID vazio neste APK.")
            return SimklDeviceAuthorization(pinCode = null, error = SimklAuthError.ClientIdMissing)
        }
        val url = SimklApiUrl.buildUrl(
            baseUrl = "https://api.simkl.com/oauth2/device",
            clientId = cleanId,
            appVersion = appVersionProvider(),
        )
        val payload = JSONObject().put("client_id", cleanId).toString()
        val resp = httpPost(SimklHttpPost(url = url, jsonBody = payload))
        if (resp.code !in 200..299) {
            SimklParser.logHttpFailure("POST /oauth2/device", resp.code, resp.body)
            return SimklDeviceAuthorization(
                pinCode = null,
                error = SimklAuthError.Http(resp.code, extractErrorDetail(resp.body)),
            )
        }
        val parsed = SimklParser.parseDeviceAuthorization(resp.body.orEmpty())
        return if (parsed != null) {
            SimklDeviceAuthorization(pinCode = parsed, error = null)
        } else {
            SimklParser.logHttpFailure("POST /oauth2/device (parse)", resp.code, resp.body)
            SimklDeviceAuthorization(
                pinCode = null,
                error = SimklAuthError.Malformed(extractErrorDetail(resp.body)),
            )
        }
    }

    /** Compatibilidade: devolve apenas o código ou `null`. */
    suspend fun requestPin(clientId: String): SimklPinCode? =
        requestDeviceAuthorization(clientId).pinCode

    suspend fun pollPinStatus(clientId: String, userCode: String): SimklPinPollResult {
        val cleanId = clientId.trim()
        val cleanCode = userCode.trim()
        if (cleanId.isEmpty() || cleanCode.isEmpty()) {
            return SimklPinPollResult.Error("Missing client_id or user_code")
        }
        val url = SimklApiUrl.buildUrl(
            baseUrl = "https://api.simkl.com/oauth2/token",
            clientId = cleanId,
            appVersion = appVersionProvider(),
        )
        val payload = JSONObject().apply {
            put("client_id", cleanId)
            put("device_code", cleanCode)
            put("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
        }.toString()
        val resp = httpPost(SimklHttpPost(url = url, jsonBody = payload))
        if (resp.code !in 200..299) {
            SimklParser.logHttpFailure("POST /oauth2/token", resp.code, resp.body)
        }
        return SimklParser.parseToken(resp.body.orEmpty(), resp.code)
    }

    /** Variante que usa o `device_code` em vez do `user_code`. */
    suspend fun pollDeviceToken(clientId: String, deviceCode: String): SimklPinPollResult =
        pollPinStatus(clientId, deviceCode)

    private fun extractErrorDetail(body: String?): String? {
        val raw = body?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val obj = runCatching { JSONObject(raw) }.getOrNull()
        return obj?.optString("error_description")?.takeIf { it.isNotBlank() }
            ?: obj?.optString("message")?.takeIf { it.isNotBlank() }
            ?: obj?.optString("error")?.takeIf { it.isNotBlank() }
            ?: raw.take(160)
    }

    companion object {
        private const val TAG = "PureGSimkl"

        suspend fun defaultSimklGet(url: String, headers: Map<String, String>): SimklHttpResponse =
            withContext(Dispatchers.IO) { execute("GET", url, null, headers) }

        suspend fun defaultSimklPost(request: SimklHttpPost): SimklHttpResponse =
            withContext(Dispatchers.IO) { execute("POST", request.url, request.jsonBody, request.headers) }

        private fun execute(
            method: String,
            url: String,
            jsonBody: String?,
            headers: Map<String, String>,
        ): SimklHttpResponse = runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Accept", "application/json")
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                if (jsonBody != null) {
                    conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
                }
                val code = conn.responseCode
                val isSuccess = code in 200..299
                val body = BoundedHttpReader.readBoundedUtf8(
                    connection = conn,
                    maxBytes = BoundedHttpReader.MAX_JSON_BYTES,
                    errorBody = !isSuccess,
                )
                SimklHttpResponse(code = code, body = body)
            } finally {
                conn.disconnect()
            }
        }.getOrElse { error ->
            runCatching { Log.w(TAG, "$method falhou sem resposta: ${error.javaClass.simpleName}") }
            SimklHttpResponse(code = -1, body = null)
        }
    }
}
