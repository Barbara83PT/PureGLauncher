package io.pureg.launcher.feature.watchnext

import android.content.Context
import io.pureg.launcher.core.coroutines.runSuspendCatching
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
import java.security.MessageDigest
import java.util.Locale

/**
 * Resultado tipado de uma chamada HTTP à API TMDB para distinguir erros de autenticação
 * (`401`/`403`) e rate-limit (`429`) de falhas genéricas de rede.
 */
sealed interface TmdbHttpResult {
    data class Success(val body: String) : TmdbHttpResult
    data class Unauthorized(val httpCode: Int) : TmdbHttpResult
    data class RateLimited(val retryAfterSeconds: Long? = null) : TmdbHttpResult
    data class Error(val httpCode: Int? = null) : TmdbHttpResult
}

fun interface TmdbHttpClient {
    suspend fun get(url: String, bearerToken: String): TmdbHttpResult
}

data class TmdbEnrichedMetadata(
    val tmdbId: Int,
    val mediaType: String,
    val releaseYear: Int? = null,
    val rating: Double? = null,
    val genres: List<String> = emptyList(),
    val overview: String? = null,
    val backdropUrl: String? = null,
    val posterUrl: String? = null,
    val logoUrl: String? = null,
    val cachedAtMillis: Long = 0L,
)

/**
 * Parser e construtor de URLs TMDB (100% puro para testes unitários).
 * Garante que os backdrops usam sempre `w1280` (nunca `original`/4K).
 */
object TmdbResponseParser {
    const val IMAGE_BASE_BACKDROP_W1280 = "https://image.tmdb.org/t/p/w1280"
    const val IMAGE_BASE_POSTER_W342 = "https://image.tmdb.org/t/p/w342"
    const val IMAGE_BASE_LOGO_W500 = "https://image.tmdb.org/t/p/w500"

    private val TRAILING_YEAR_PATTERN = Regex("""\s*\(\d{4}\)\s*$""")

    fun normalizeSearchTitle(rawTitle: String): String {
        return rawTitle.replace(TRAILING_YEAR_PATTERN, "").trim()
    }

    fun buildBackdropW1280Url(backdropPath: String?): String? {
        val clean = backdropPath?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: return null
        val normalizedPath = if (clean.startsWith("/")) clean else "/$clean"
        return "$IMAGE_BASE_BACKDROP_W1280$normalizedPath"
    }

    fun buildPosterW342Url(posterPath: String?): String? {
        val clean = posterPath?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: return null
        val normalizedPath = if (clean.startsWith("/")) clean else "/$clean"
        return "$IMAGE_BASE_POSTER_W342$normalizedPath"
    }

    fun buildLogoW500Url(logoPath: String?): String? {
        val clean = logoPath?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: return null
        val normalizedPath = if (clean.startsWith("/")) clean else "/$clean"
        return "$IMAGE_BASE_LOGO_W500$normalizedPath"
    }

    fun parseSearchBestMatch(json: String, preferredYear: Int? = null): TmdbSearchHit? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val results = root.optJSONArray("results") ?: return null
        var fallbackHit: TmdbSearchHit? = null

        for (i in 0 until results.length()) {
            val obj = results.optJSONObject(i) ?: continue
            val mediaType = obj.optString("media_type").trim()
            if (mediaType != "movie" && mediaType != "tv") continue
            val id = obj.optInt("id", -1)
            if (id <= 0) continue

            val dateStr = if (mediaType == "movie") {
                obj.optString("release_date")
            } else {
                obj.optString("first_air_date")
            }
            val year = dateStr.take(4).toIntOrNull()
            val hit = TmdbSearchHit(
                id = id,
                mediaType = mediaType,
                releaseYear = year,
                rating = obj.optDouble("vote_average", Double.NaN).takeIf { !it.isNaN() && it > 0.0 },
                overview = obj.optString("overview").trim().takeIf { it.isNotEmpty() },
                backdropPath = obj.optString("backdrop_path").trim().takeIf { it.isNotEmpty() && it != "null" },
            )
            if (preferredYear != null && year == preferredYear) {
                return hit
            }
            if (fallbackHit == null) {
                fallbackHit = hit
            }
        }
        return fallbackHit
    }

    fun parseDetailsMetadata(
        detailsJson: String,
        imagesJson: String?,
        hit: TmdbSearchHit,
        nowMillis: Long,
    ): TmdbEnrichedMetadata {
        val details = runCatching { JSONObject(detailsJson) }.getOrNull()
        val genresList = mutableListOf<String>()
        val genresArray = details?.optJSONArray("genres")
        if (genresArray != null) {
            for (i in 0 until genresArray.length()) {
                val name = genresArray.optJSONObject(i)?.optString("name")?.trim().orEmpty()
                if (name.isNotEmpty() && genresList.size < 3) {
                    genresList.add(name)
                }
            }
        }
        val overview = details?.optString("overview")?.trim()?.takeIf { it.isNotEmpty() } ?: hit.overview
        val rating = details?.optDouble("vote_average", Double.NaN)
            ?.takeIf { !it.isNaN() && it > 0.0 }
            ?: hit.rating
        val backdropPath = details?.optString("backdrop_path")?.trim()
            ?.takeIf { it.isNotEmpty() && it != "null" }
            ?: hit.backdropPath
        val posterPath = details?.optString("poster_path")?.trim()
            ?.takeIf { it.isNotEmpty() && it != "null" }

        val logoPath = imagesJson?.let { parseBestLogoPath(it) }

        return TmdbEnrichedMetadata(
            tmdbId = hit.id,
            mediaType = hit.mediaType,
            releaseYear = hit.releaseYear,
            rating = rating,
            genres = genresList,
            overview = overview,
            backdropUrl = buildBackdropW1280Url(backdropPath),
            posterUrl = buildPosterW342Url(posterPath),
            logoUrl = buildLogoW500Url(logoPath),
            cachedAtMillis = nowMillis,
        )
    }

    fun parseBestLogoPath(imagesJson: String): String? {
        val root = runCatching { JSONObject(imagesJson) }.getOrNull() ?: return null
        val logos = root.optJSONArray("logos") ?: return null
        var firstValid: String? = null
        for (i in 0 until logos.length()) {
            val obj = logos.optJSONObject(i) ?: continue
            val path = obj.optString("file_path").trim()
            if (path.isEmpty() || path == "null") continue
            if (path.endsWith(".png", ignoreCase = true)) {
                return path
            }
            if (firstValid == null) {
                firstValid = path
            }
        }
        return firstValid
    }
}

data class TmdbSearchHit(
    val id: Int,
    val mediaType: String,
    val releaseYear: Int?,
    val rating: Double?,
    val overview: String?,
    val backdropPath: String?,
)

/**
 * Cache persistente leve em disco para metadados TMDB (TTL 72h, máx. 80 registos).
 */
class TmdbDiskCache(
    private val cacheFile: File,
    private val ttlMillis: Long = DEFAULT_TTL_MILLIS,
    private val maxEntries: Int = 80,
) {
    private val mutex = Mutex()
    private var loaded = false
    private val entries = LinkedHashMap<String, TmdbEnrichedMetadata>()

    suspend fun get(key: String, nowMillis: Long = System.currentTimeMillis()): TmdbEnrichedMetadata? =
        mutex.withLock {
            ensureLoadedLocked(nowMillis)
            val hit = entries[key] ?: return@withLock null
            if (nowMillis - hit.cachedAtMillis > ttlMillis) {
                entries.remove(key)
                persistLocked()
                return@withLock null
            }
            hit
        }

    suspend fun put(key: String, metadata: TmdbEnrichedMetadata, nowMillis: Long = System.currentTimeMillis()) =
        mutex.withLock {
            ensureLoadedLocked(nowMillis)
            entries[key] = metadata.copy(cachedAtMillis = nowMillis)
            while (entries.size > maxEntries) {
                val oldestKey = entries.keys.firstOrNull() ?: break
                entries.remove(oldestKey)
            }
            persistLocked()
        }

    private fun ensureLoadedLocked(nowMillis: Long) {
        if (loaded) return
        loaded = true
        if (!cacheFile.exists()) return
        runCatching {
            val root = JSONObject(cacheFile.readText())
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val obj = root.optJSONObject(k) ?: continue
                val cachedAt = obj.optLong("cachedAtMillis", 0L)
                if (nowMillis - cachedAt > ttlMillis) continue
                val genresArr = obj.optJSONArray("genres") ?: JSONArray()
                val genres = buildList {
                    for (i in 0 until genresArr.length()) {
                        val g = genresArr.optString(i).trim()
                        if (g.isNotEmpty()) add(g)
                    }
                }
                entries[k] = TmdbEnrichedMetadata(
                    tmdbId = obj.optInt("tmdbId", 0),
                    mediaType = obj.optString("mediaType", "movie"),
                    releaseYear = obj.optInt("releaseYear", -1).takeIf { it > 0 },
                    rating = obj.optDouble("rating", Double.NaN).takeIf { !it.isNaN() },
                    genres = genres,
                    overview = obj.optString("overview").takeIf { it.isNotBlank() },
                    backdropUrl = obj.optString("backdropUrl").takeIf { it.isNotBlank() },
                    posterUrl = obj.optString("posterUrl").takeIf { it.isNotBlank() },
                    logoUrl = obj.optString("logoUrl").takeIf { it.isNotBlank() },
                    cachedAtMillis = cachedAt,
                )
            }
        }
    }

    private fun persistLocked() {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            val root = JSONObject()
            entries.forEach { (k, v) ->
                val obj = JSONObject().apply {
                    put("tmdbId", v.tmdbId)
                    put("mediaType", v.mediaType)
                    v.releaseYear?.let { put("releaseYear", it) }
                    v.rating?.let { put("rating", it) }
                    put("genres", JSONArray(v.genres))
                    v.overview?.let { put("overview", it) }
                    v.backdropUrl?.let { put("backdropUrl", it) }
                    v.posterUrl?.let { put("posterUrl", it) }
                    v.logoUrl?.let { put("logoUrl", it) }
                    put("cachedAtMillis", v.cachedAtMillis)
                }
                root.put(k, obj)
            }
            cacheFile.writeText(root.toString())
        }
    }

    companion object {
        const val DEFAULT_TTL_MILLIS = 72L * 60L * 60L * 1000L
    }
}

/**
 * Cliente TMDB opcional para enriquecer itens de "Continuar a Ver".
 * Sem token configurado, devolve o item original intacto sem qualquer pedido de rede.
 *
 * Auditoria [ALTO-06]: inclui *circuit-breaker* para HTTP `401`/`403` (interrompe imediatamente
 * tempestades de pedidos em lote e fallbacks `en-US` quando o token é inválido/revogado,
 * rearmando automaticamente assim que o utilizador altera/guarda um novo token) e cooldown
 * para HTTP `429`.
 */
class TmdbEnrichmentClient private constructor(
    private val diskCache: TmdbDiskCache,
    private val httpClient: TmdbHttpClient,
    private val nowProvider: () -> Long,
) {
    @Volatile
    private var blockedAuthTokenHash: String? = null

    @Volatile
    private var rateLimitedUntilMillis: Long = 0L

    constructor(context: Context) : this(
        diskCache = TmdbDiskCache(File(context.cacheDir, "tmdb_hero_cache.json")),
        httpClient = TmdbHttpClient(::defaultHttpGetResult),
        nowProvider = { System.currentTimeMillis() },
    )

    constructor(
        diskCache: TmdbDiskCache,
        httpGet: suspend (url: String, bearerToken: String) -> String?,
        nowProvider: () -> Long = { System.currentTimeMillis() },
    ) : this(
        diskCache = diskCache,
        httpClient = TmdbHttpClient { url, token ->
            val body = httpGet(url, token)
            if (body != null) TmdbHttpResult.Success(body) else TmdbHttpResult.Error()
        },
        nowProvider = nowProvider,
    )

    fun isAuthCircuitOpen(readAccessToken: String): Boolean {
        val clean = readAccessToken.trim()
        if (clean.isEmpty()) return false
        val blockedHash = blockedAuthTokenHash ?: return false
        return blockedHash == tokenFingerprint(clean)
    }

    fun resetAuthCircuit() {
        blockedAuthTokenHash = null
        rateLimitedUntilMillis = 0L
    }

    suspend fun enrichItem(
        item: ContinueWatchingItem,
        readAccessToken: String,
        languageTag: String,
    ): ContinueWatchingItem {
        val token = readAccessToken.trim()
        if (token.isEmpty()) return item

        val cleanTitle = TmdbResponseParser.normalizeSearchTitle(item.title)
        if (cleanTitle.isEmpty()) return item

        val primaryLang = languageTag.trim().ifEmpty { Locale.getDefault().toLanguageTag() }
        val cacheKey = if (item.tmdbId != null && item.tmdbId > 0) {
            "id:${item.tmdbId}|${resolveTmdbMediaType(item.mediaType)}|$primaryLang"
        } else {
            "${cleanTitle.lowercase(Locale.ROOT)}|${item.releaseYear ?: ""}|$primaryLang"
        }
        val now = nowProvider()

        val cached = diskCache.get(cacheKey, now)
        if (cached != null) {
            return applyMetadata(item, cached)
        }

        // Circuit-breaker ativo para este token (401/403) ou janela de rate-limit (429):
        // evita tempestade de pedidos de rede sem bloquear a UI.
        val tokenHash = tokenFingerprint(token)
        if (blockedAuthTokenHash == tokenHash) {
            return item
        }
        // Se o token mudou face ao bloqueado anteriormente, rearma automaticamente.
        if (blockedAuthTokenHash != null && blockedAuthTokenHash != tokenHash) {
            blockedAuthTokenHash = null
            rateLimitedUntilMillis = 0L
        }
        if (now < rateLimitedUntilMillis) {
            return item
        }

        val fetched = (item.tmdbId?.takeIf { it > 0 }?.let { directId ->
            fetchByTmdbId(
                tmdbId = directId,
                mediaType = resolveTmdbMediaType(item.mediaType),
                fallbackYear = item.releaseYear,
                primaryLanguage = primaryLang,
                token = token,
                tokenHash = tokenHash,
                now = now,
            )
        } ?: fetchFromTmdb(
            title = cleanTitle,
            year = item.releaseYear,
            primaryLanguage = primaryLang,
            token = token,
            tokenHash = tokenHash,
            now = now,
        )) ?: return item

        diskCache.put(cacheKey, fetched, now)
        return applyMetadata(item, fetched)
    }

    private suspend fun executeGuardedGet(
        url: String,
        token: String,
        tokenHash: String,
        now: Long,
    ): TmdbHttpResult {
        if (blockedAuthTokenHash == tokenHash) {
            return TmdbHttpResult.Unauthorized(401)
        }
        if (now < rateLimitedUntilMillis) {
            return TmdbHttpResult.RateLimited()
        }
        val result = httpClient.get(url, token)
        when (result) {
            is TmdbHttpResult.Unauthorized -> {
                blockedAuthTokenHash = tokenHash
            }
            is TmdbHttpResult.RateLimited -> {
                val cooldownSec = (result.retryAfterSeconds ?: DEFAULT_RATE_LIMIT_COOLDOWN_SECONDS)
                    .coerceIn(10L, MAX_RATE_LIMIT_COOLDOWN_SECONDS)
                rateLimitedUntilMillis = now + cooldownSec * 1000L
            }
            is TmdbHttpResult.Success,
            is TmdbHttpResult.Error -> Unit
        }
        return result
    }

    private fun isCircuitTripped(result: TmdbHttpResult): Boolean =
        result is TmdbHttpResult.Unauthorized || result is TmdbHttpResult.RateLimited

    private fun resolveTmdbMediaType(rawType: String?): String {
        return when (rawType?.trim()?.lowercase(Locale.ROOT)) {
            "show", "tv", "series", "anime" -> "tv"
            else -> "movie"
        }
    }

    private suspend fun fetchByTmdbId(
        tmdbId: Int,
        mediaType: String,
        fallbackYear: Int?,
        primaryLanguage: String,
        token: String,
        tokenHash: String,
        now: Long,
    ): TmdbEnrichedMetadata? = withContext(Dispatchers.IO) {
        val detailsUrl = "https://api.themoviedb.org/3/$mediaType/$tmdbId?language=$primaryLanguage"
        val primaryResult = executeGuardedGet(detailsUrl, token, tokenHash, now)
        if (isCircuitTripped(primaryResult)) return@withContext null

        var detailsJson = (primaryResult as? TmdbHttpResult.Success)?.body
        if (detailsJson == null && !primaryLanguage.startsWith("en", ignoreCase = true)) {
            val fallbackResult = executeGuardedGet(
                "https://api.themoviedb.org/3/$mediaType/$tmdbId?language=en-US",
                token,
                tokenHash,
                now,
            )
            if (isCircuitTripped(fallbackResult)) return@withContext null
            detailsJson = (fallbackResult as? TmdbHttpResult.Success)?.body
        }
        detailsJson ?: return@withContext null

        val shortLang = primaryLanguage.substringBefore("-")
        val imagesUrl = "https://api.themoviedb.org/3/$mediaType/$tmdbId/images?include_image_language=$shortLang,en,null"
        val imagesResult = executeGuardedGet(imagesUrl, token, tokenHash, now)
        val imagesJson = (imagesResult as? TmdbHttpResult.Success)?.body

        val detailsObj = runCatching { JSONObject(detailsJson) }.getOrNull()
        val dateStr = if (mediaType == "movie") {
            detailsObj?.optString("release_date").orEmpty()
        } else {
            detailsObj?.optString("first_air_date").orEmpty()
        }
        val year = dateStr.take(4).toIntOrNull() ?: fallbackYear
        val syntheticHit = TmdbSearchHit(
            id = tmdbId,
            mediaType = mediaType,
            releaseYear = year,
            rating = null,
            overview = null,
            backdropPath = null,
        )
        TmdbResponseParser.parseDetailsMetadata(
            detailsJson = detailsJson,
            imagesJson = imagesJson,
            hit = syntheticHit,
            nowMillis = now,
        )
    }

    private suspend fun fetchFromTmdb(
        title: String,
        year: Int?,
        primaryLanguage: String,
        token: String,
        tokenHash: String,
        now: Long,
    ): TmdbEnrichedMetadata? = withContext(Dispatchers.IO) {
        val encodedQuery = URLEncoder.encode(title, "UTF-8")
        val searchUrl = "https://api.themoviedb.org/3/search/multi?query=$encodedQuery&language=$primaryLanguage&include_adult=false"
        val searchResult = executeGuardedGet(searchUrl, token, tokenHash, now)
        if (isCircuitTripped(searchResult)) return@withContext null
        val searchJson = (searchResult as? TmdbHttpResult.Success)?.body ?: return@withContext null
        var hit = TmdbResponseParser.parseSearchBestMatch(searchJson, year)

        if (hit == null && !primaryLanguage.startsWith("en", ignoreCase = true)) {
            val fallbackSearchUrl = "https://api.themoviedb.org/3/search/multi?query=$encodedQuery&language=en-US&include_adult=false"
            val fallbackResult = executeGuardedGet(fallbackSearchUrl, token, tokenHash, now)
            if (isCircuitTripped(fallbackResult)) return@withContext null
            val fallbackJson = (fallbackResult as? TmdbHttpResult.Success)?.body
            if (fallbackJson != null) {
                hit = TmdbResponseParser.parseSearchBestMatch(fallbackJson, year)
            }
        }
        if (hit == null) return@withContext null

        val detailsUrl = "https://api.themoviedb.org/3/${hit.mediaType}/${hit.id}?language=$primaryLanguage"
        val detailsResult = executeGuardedGet(detailsUrl, token, tokenHash, now)
        if (isCircuitTripped(detailsResult)) return@withContext null
        var detailsJson = (detailsResult as? TmdbHttpResult.Success)?.body
        if (detailsJson == null && !primaryLanguage.startsWith("en", ignoreCase = true)) {
            val fallbackDetailsResult = executeGuardedGet(
                "https://api.themoviedb.org/3/${hit.mediaType}/${hit.id}?language=en-US",
                token,
                tokenHash,
                now,
            )
            if (isCircuitTripped(fallbackDetailsResult)) return@withContext null
            detailsJson = (fallbackDetailsResult as? TmdbHttpResult.Success)?.body
        }

        val shortLang = primaryLanguage.substringBefore("-")
        val imagesUrl = "https://api.themoviedb.org/3/${hit.mediaType}/${hit.id}/images?include_image_language=$shortLang,en,null"
        val imagesResult = executeGuardedGet(imagesUrl, token, tokenHash, now)
        val imagesJson = (imagesResult as? TmdbHttpResult.Success)?.body

        if (detailsJson == null) {
            return@withContext TmdbEnrichedMetadata(
                tmdbId = hit.id,
                mediaType = hit.mediaType,
                releaseYear = hit.releaseYear,
                rating = hit.rating,
                overview = hit.overview,
                backdropUrl = TmdbResponseParser.buildBackdropW1280Url(hit.backdropPath),
                logoUrl = imagesJson?.let { TmdbResponseParser.buildLogoW500Url(TmdbResponseParser.parseBestLogoPath(it)) },
                cachedAtMillis = now,
            )
        }

        TmdbResponseParser.parseDetailsMetadata(
            detailsJson = detailsJson,
            imagesJson = imagesJson,
            hit = hit,
            nowMillis = now,
        )
    }

    private fun applyMetadata(
        item: ContinueWatchingItem,
        meta: TmdbEnrichedMetadata,
    ): ContinueWatchingItem {
        return item.copy(
            tmdbId = meta.tmdbId,
            releaseYear = item.releaseYear ?: meta.releaseYear,
            rating = meta.rating ?: item.rating,
            genres = meta.genres.ifEmpty { item.genres },
            overview = meta.overview ?: item.overview,
            backdropUrl = meta.backdropUrl ?: item.backdropUrl,
            posterUrl = meta.posterUrl ?: item.posterUrl,
            logoUrl = meta.logoUrl ?: item.logoUrl,
        )
    }

    companion object {
        private const val DEFAULT_RATE_LIMIT_COOLDOWN_SECONDS = 60L
        private const val MAX_RATE_LIMIT_COOLDOWN_SECONDS = 300L

        fun withTypedHttp(
            diskCache: TmdbDiskCache,
            httpGetResult: suspend (url: String, bearerToken: String) -> TmdbHttpResult,
            nowProvider: () -> Long = { System.currentTimeMillis() },
        ): TmdbEnrichmentClient = TmdbEnrichmentClient(
            diskCache = diskCache,
            httpClient = TmdbHttpClient { url, token -> httpGetResult(url, token) },
            nowProvider = nowProvider,
        )

        private fun tokenFingerprint(token: String): String {
            return runCatching {
                MessageDigest.getInstance("SHA-256")
                    .digest(token.toByteArray(Charsets.UTF_8))
                    .joinToString("") { "%02x".format(it) }
            }.getOrDefault(token.hashCode().toString())
        }

        private suspend fun defaultHttpGetResult(url: String, bearerToken: String): TmdbHttpResult =
            withContext(Dispatchers.IO) {
                runSuspendCatching {
                    val conn = (URL(url).openConnection() as? HttpURLConnection)
                        ?: return@runSuspendCatching TmdbHttpResult.Error()
                    conn.apply {
                        requestMethod = "GET"
                        connectTimeout = 6000
                        readTimeout = 6000
                        setRequestProperty("Authorization", "Bearer $bearerToken")
                        setRequestProperty("Accept", "application/json")
                    }
                    try {
                        val code = conn.responseCode
                        when {
                            code in 200..299 -> {
                                val body = BoundedHttpReader.readBoundedUtf8(
                                    connection = conn,
                                    maxBytes = BoundedHttpReader.MAX_JSON_BYTES,
                                ) ?: return@runSuspendCatching TmdbHttpResult.Error(httpCode = code)
                                TmdbHttpResult.Success(body)
                            }
                            code == HttpURLConnection.HTTP_UNAUTHORIZED ||
                                code == HttpURLConnection.HTTP_FORBIDDEN -> {
                                TmdbHttpResult.Unauthorized(code)
                            }
                            code == 429 -> {
                                val retryAfter = conn.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
                                TmdbHttpResult.RateLimited(retryAfterSeconds = retryAfter)
                            }
                            else -> TmdbHttpResult.Error(httpCode = code)
                        }
                    } finally {
                        conn.disconnect()
                    }
                }.getOrDefault(TmdbHttpResult.Error())
            }
    }
}
