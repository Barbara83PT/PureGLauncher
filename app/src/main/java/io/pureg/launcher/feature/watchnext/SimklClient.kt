package io.pureg.launcher.feature.watchnext

import android.content.Context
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
    val expiresInSeconds: Int,
    val intervalSeconds: Int,
)

sealed interface SimklPinPollResult {
    data object Pending : SimklPinPollResult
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
 * Parser 100% puro para respostas da API Simkl (PIN, Activities e Watching).
 */
object SimklParser {

    fun parsePinCode(json: String): SimklPinCode? {
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val userCode = obj.optString("user_code").trim()
        if (userCode.isEmpty()) return null
        val verificationUrl = obj.optString("verification_url").trim().ifEmpty { "https://simkl.com/pin" }
        val expiresIn = obj.optInt("expires_in", 900).coerceAtLeast(30)
        val interval = obj.optInt("interval", 5).coerceAtLeast(3)
        return SimklPinCode(
            userCode = userCode,
            verificationUrl = verificationUrl,
            expiresInSeconds = expiresIn,
            intervalSeconds = interval,
        )
    }

    fun parsePinPoll(json: String, httpCode: Int = 200): SimklPinPollResult {
        if (httpCode == 404 || httpCode == 410) return SimklPinPollResult.Expired
        val obj = runCatching { JSONObject(json) }.getOrNull()
            ?: return if (httpCode in 200..299) SimklPinPollResult.Pending else SimklPinPollResult.Error("HTTP $httpCode")

        val accessToken = obj.optString("access_token").trim()
        if (accessToken.isNotEmpty()) {
            return SimklPinPollResult.Authorized(accessToken)
        }
        val resultStr = obj.optString("result").trim().lowercase()
        val message = obj.optString("message").trim()
        return when {
            resultStr == "ko" && message.contains("expired", ignoreCase = true) -> SimklPinPollResult.Expired
            resultStr == "ko" || message.contains("pending", ignoreCase = true) || httpCode == 200 -> SimklPinPollResult.Pending
            else -> SimklPinPollResult.Error(message.ifEmpty { "HTTP $httpCode" })
        }
    }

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
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList<ContinueWatchingItem>() to emptySet()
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
            lastEngagementMillis = engagementMillis,
        )
    }
}

/**
 * Cache persistente leve em disco para arranque instantâneo de itens Simkl.
 */
class SimklDiskCache(
    private val cacheFile: File,
) {
    private val mutex = Mutex()

    fun readSync(): SimklCachedSnapshot {
        if (!cacheFile.exists()) return SimklCachedSnapshot()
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
                        put("lastEngagementMillis", item.lastEngagementMillis)
                    },
                )
            }
            val root = JSONObject().apply {
                put("activitySignature", snapshot.activitySignature)
                put("items", arr)
            }
            cacheFile.writeText(root.toString())
        }
    }

    suspend fun clear() = mutex.withLock {
        runCatching {
            if (cacheFile.exists()) cacheFile.delete()
        }
    }
}

data class SimklHttpResponse(
    val code: Int,
    val body: String?,
)

/**
 * Cliente OAuth PIN do Simkl para TV (sem WebView, 100% comando D-Pad friendly).
 */
class SimklPinAuthClient(
    private val appVersionProvider: () -> String = { "0.0.21" },
    private val httpGet: suspend (url: String, headers: Map<String, String>) -> SimklHttpResponse = ::defaultSimklGet,
) {
    suspend fun requestPin(clientId: String): SimklPinCode? {
        val cleanId = clientId.trim()
        if (cleanId.isEmpty()) return null
        val url = SimklApiUrl.buildUrl(
            baseUrl = "https://api.simkl.com/oauth/pin",
            clientId = cleanId,
            appVersion = appVersionProvider(),
        )
        val resp = httpGet(url, emptyMap())
        val body = resp.body ?: return null
        if (resp.code !in 200..299) return null
        return SimklParser.parsePinCode(body)
    }

    suspend fun pollPinStatus(clientId: String, userCode: String): SimklPinPollResult {
        val cleanId = clientId.trim()
        val cleanCode = userCode.trim()
        if (cleanId.isEmpty() || cleanCode.isEmpty()) {
            return SimklPinPollResult.Error("Missing client_id or user_code")
        }
        val url = SimklApiUrl.buildUrl(
            baseUrl = "https://api.simkl.com/oauth/pin/$cleanCode",
            clientId = cleanId,
            appVersion = appVersionProvider(),
        )
        val resp = httpGet(url, emptyMap())
        val body = resp.body.orEmpty()
        return SimklParser.parsePinPoll(body, resp.code)
    }

    companion object {
        suspend fun defaultSimklGet(url: String, headers: Map<String, String>): SimklHttpResponse =
            withContext(Dispatchers.IO) {
                runCatching {
                    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 7000
                        readTimeout = 7000
                        setRequestProperty("Accept", "application/json")
                        headers.forEach { (k, v) -> setRequestProperty(k, v) }
                    }
                    try {
                        val code = conn.responseCode
                        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                        val body = stream?.bufferedReader()?.use { it.readText() }
                        SimklHttpResponse(code = code, body = body)
                    } finally {
                        conn.disconnect()
                    }
                }.getOrElse {
                    SimklHttpResponse(code = -1, body = null)
                }
            }
    }
}
