package io.pureg.launcher.feature.personalmessage

import io.pureg.launcher.core.coroutines.PureGCoroutineHandlers
import io.pureg.launcher.core.network.BoundedHttpReader
import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.time.LocalDate

/**
 * Repositório leve para sincronizar e analisar o ficheiro `.txt` do Cartão de Mensagem Diária / Surpresa.
 * - Atualiza exclusivamente em primeiro plano no `Dispatchers.IO` (timeout 5 s) sem serviços em segundo plano.
 * - Mantém cache offline em DataStore e nunca regista conteúdos das mensagens no logcat.
 */
class PersonalMessageRepository(
    private val preferencesRepository: LauncherPreferencesRepository,
    exceptionHandler: CoroutineExceptionHandler = PureGCoroutineHandlers.defaultHandler("PersonalMessage"),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val syncMutex = Mutex()

    private val _parsedFeed = MutableStateFlow(ParsedPersonalMessageFeed())
    val parsedFeed: StateFlow<ParsedPersonalMessageFeed> = _parsedFeed.asStateFlow()

    private val _syncStatus = MutableStateFlow<PersonalMessageSyncStatus>(PersonalMessageSyncStatus.Idle)
    val syncStatus: StateFlow<PersonalMessageSyncStatus> = _syncStatus.asStateFlow()

    @Volatile
    private var lastParsedRawCache: String? = null

    init {
        scope.launch {
            preferencesRepository.preferences.collectLatest { prefs ->
                updateParsedFeedFromCache(prefs.personalMessageCachedContent)
            }
        }
    }

    private fun updateParsedFeedFromCache(rawCache: String) {
        if (rawCache == lastParsedRawCache) return
        lastParsedRawCache = rawCache
        _parsedFeed.value = PersonalMessageParser.parseFeed(rawCache)
    }

    fun syncIfNeeded(force: Boolean = false) {
        scope.launch {
            if (syncMutex.isLocked && !force) return@launch
            syncMutex.withLock {
                val prefs = preferencesRepository.preferences.first()
                if (!prefs.personalMessageEnabled) return@withLock

                val normalizedUrl = PersonalMessageParser.normalizeFeedUrl(prefs.personalMessageFeedUrl)
                    ?: return@withLock

                val nowMillis = System.currentTimeMillis()
                if (!force && !isSyncDue(prefs.personalMessageLastSyncMillis, nowMillis)) {
                    return@withLock
                }

                performNetworkSync(normalizedUrl = normalizedUrl, today = LocalDate.now())
            }
        }
    }

    suspend fun testAndSyncNow(rawUrlOverride: String? = null): PersonalMessageSyncStatus {
        return syncMutex.withLock {
            val prefs = preferencesRepository.preferences.first()
            val candidateUrl = rawUrlOverride ?: prefs.personalMessageFeedUrl
            val normalizedUrl = PersonalMessageParser.normalizeFeedUrl(candidateUrl)
            if (normalizedUrl == null) {
                _syncStatus.value = PersonalMessageSyncStatus.InvalidUrl
                return@withLock PersonalMessageSyncStatus.InvalidUrl
            }

            if (normalizedUrl != prefs.personalMessageFeedUrl) {
                preferencesRepository.setPersonalMessageFeedUrl(normalizedUrl)
            }

            performNetworkSync(normalizedUrl = normalizedUrl, today = LocalDate.now())
        }
    }

    fun resetSyncStatus() {
        _syncStatus.value = PersonalMessageSyncStatus.Idle
    }

    private suspend fun performNetworkSync(
        normalizedUrl: String,
        today: LocalDate,
    ): PersonalMessageSyncStatus {
        _syncStatus.value = PersonalMessageSyncStatus.Syncing

        val fetchOutcome = withContext(Dispatchers.IO) {
            fetchHttpsText(normalizedUrl)
        }

        val fetchedText = when (fetchOutcome) {
            is FetchOutcome.Success -> fetchOutcome.text
            is FetchOutcome.HttpError -> {
                val status = PersonalMessageSyncStatus.NetworkFailure(httpStatusCode = fetchOutcome.code)
                _syncStatus.value = status
                return status
            }
            FetchOutcome.InvalidProtocol -> {
                _syncStatus.value = PersonalMessageSyncStatus.InvalidUrl
                return PersonalMessageSyncStatus.InvalidUrl
            }
            FetchOutcome.NetworkError -> {
                val status = PersonalMessageSyncStatus.NetworkFailure(httpStatusCode = null)
                _syncStatus.value = status
                return status
            }
        }

        val nowMillis = System.currentTimeMillis()
        preferencesRepository.savePersonalMessageSyncCache(
            content = fetchedText,
            syncedAtMillis = nowMillis,
        )
        val parsed = PersonalMessageParser.parseFeed(fetchedText)
        lastParsedRawCache = fetchedText
        _parsedFeed.value = parsed

        val stats = parsed.stats
        val status = if (stats.totalMessagesCount == 0) {
            PersonalMessageSyncStatus.EmptyContent
        } else {
            val resolvedToday = PersonalMessageParser.resolveForDate(
                feed = parsed,
                date = today,
            )
            PersonalMessageSyncStatus.Success(
                promptsCount = stats.promptsCount,
                messagesCount = stats.totalMessagesCount,
                hasActiveForToday = resolvedToday != null,
                syncedAtMillis = nowMillis,
            )
        }
        _syncStatus.value = status
        return status
    }

    private fun isSyncDue(lastSyncMillis: Long, nowMillis: Long): Boolean {
        if (lastSyncMillis <= 0L) return true
        return nowMillis - lastSyncMillis >= SYNC_INTERVAL_MILLIS
    }

    private sealed interface FetchOutcome {
        data class Success(val text: String) : FetchOutcome
        data class HttpError(val code: Int) : FetchOutcome
        data object InvalidProtocol : FetchOutcome
        data object NetworkError : FetchOutcome
    }

    private fun fetchHttpsText(initialUrl: String): FetchOutcome {
        var currentUrl = initialUrl
        for (hop in 0..MAX_REDIRECTS) {
            if (!currentUrl.startsWith("https://", ignoreCase = true)) {
                return FetchOutcome.InvalidProtocol
            }

            var connection: HttpURLConnection? = null
            try {
                val conn = (URL(currentUrl).openConnection() as? HttpURLConnection)
                    ?: return FetchOutcome.NetworkError
                connection = conn
                conn.instanceFollowRedirects = false
                conn.connectTimeout = HTTP_TIMEOUT_MS
                conn.readTimeout = HTTP_TIMEOUT_MS
                conn.useCaches = false
                conn.requestMethod = "GET"
                conn.setRequestProperty("Accept", "text/plain; charset=utf-8")
                conn.setRequestProperty("Cache-Control", "no-cache")
                conn.setRequestProperty("User-Agent", "PureGLauncher/1.0")

                val statusCode = conn.responseCode
                if (statusCode in REDIRECT_CODES) {
                    val location = conn.getHeaderField("Location").orEmpty().trim()
                    if (location.isEmpty()) {
                        return FetchOutcome.HttpError(statusCode)
                    }
                    val resolvedTarget = runCatching {
                        URI(currentUrl).resolve(location).toString()
                    }.getOrNull() ?: return FetchOutcome.InvalidProtocol
                    currentUrl = PersonalMessageParser.normalizeFeedUrl(resolvedTarget)
                        ?: return FetchOutcome.InvalidProtocol
                    continue
                }

                if (statusCode !in 200..299) {
                    return FetchOutcome.HttpError(statusCode)
                }

                val body = BoundedHttpReader.readBoundedUtf8(conn, MAX_FEED_BYTES)
                    ?: return FetchOutcome.NetworkError
                return FetchOutcome.Success(body)
            } catch (_: IOException) {
                return FetchOutcome.NetworkError
            } catch (_: SecurityException) {
                return FetchOutcome.NetworkError
            } catch (_: IllegalArgumentException) {
                return FetchOutcome.NetworkError
            } finally {
                connection?.disconnect()
            }
        }
        return FetchOutcome.NetworkError
    }

    companion object {
        const val HTTP_TIMEOUT_MS = 5_000
        const val SYNC_INTERVAL_MILLIS = 15L * 60L * 1000L
        private const val MAX_FEED_BYTES = 512 * 1024
        private const val MAX_REDIRECTS = 3
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
