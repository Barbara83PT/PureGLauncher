package io.pureg.launcher.feature.personalmessage

import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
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
import java.io.ByteArrayOutputStream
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
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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

            val connection = (URL(currentUrl).openConnection() as? HttpURLConnection)
                ?: return FetchOutcome.NetworkError

            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = HTTP_TIMEOUT_MS
                connection.readTimeout = HTTP_TIMEOUT_MS
                connection.useCaches = false
                connection.requestMethod = "GET"
                connection.setRequestProperty("Accept", "text/plain; charset=utf-8")
                connection.setRequestProperty("Cache-Control", "no-cache")
                connection.setRequestProperty("User-Agent", "PureGLauncher/1.0")

                val statusCode = connection.responseCode
                if (statusCode in REDIRECT_CODES) {
                    val location = connection.getHeaderField("Location").orEmpty().trim()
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

                val body = readBoundedUtf8(connection)
                return FetchOutcome.Success(body)
            } catch (_: IOException) {
                return FetchOutcome.NetworkError
            } catch (_: SecurityException) {
                return FetchOutcome.NetworkError
            } finally {
                connection.disconnect()
            }
        }
        return FetchOutcome.NetworkError
    }

    private fun readBoundedUtf8(connection: HttpURLConnection): String {
        connection.inputStream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var remaining = MAX_FEED_BYTES
            while (remaining > 0) {
                val read = input.read(buffer, 0, minOf(buffer.size, remaining))
                if (read <= 0) break
                out.write(buffer, 0, read)
                remaining -= read
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }

    companion object {
        const val HTTP_TIMEOUT_MS = 5_000
        const val SYNC_INTERVAL_MILLIS = 15L * 60L * 1000L
        private const val MAX_FEED_BYTES = 512 * 1024
        private const val MAX_REDIRECTS = 3
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
