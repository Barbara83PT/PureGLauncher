package io.pureg.launcher.feature.updater

import io.pureg.launcher.core.coroutines.runSuspendCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Cliente HTTP público para a API de Releases do GitHub, com diagnóstico detalhado de erros
 * e validação segura de integridade SHA-256.
 */
class GitHubReleaseClient {

    sealed interface ReleaseFetchResult {
        data class Success(
            val release: GitHubReleaseInfo,
            /** ETag da resposta (para o próximo `If-None-Match` no ciclo automático). */
            val etag: String? = null,
            /** Corpo JSON cru da resposta (para cache no `UpdateCheckStateStore`). */
            val rawJson: String = "",
        ) : ReleaseFetchResult

        /** HTTP 304: a release não mudou desde a última verificação concluída. */
        data class NotModified(val etag: String? = null) : ReleaseFetchResult

        data class Failure(
            val errorKind: UpdaterErrorKind,
            val detail: String? = null,
        ) : ReleaseFetchResult
    }

    data class DownloadProgress(
        val percent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long,
    )

    sealed interface AssetDownloadResult {
        data class Success(val file: File, val sha256Hex: String) : AssetDownloadResult
        data class Failure(
            val errorKind: UpdaterErrorKind,
            val detail: String? = null,
        ) : AssetDownloadResult
    }

    private data class JsonHttpResponse(
        val statusCode: Int,
        val rateRemaining: String?,
        val etag: String?,
        val body: String,
    ) {
        fun safeMessage(): String? {
            if (body.isBlank()) return null
            val raw = runCatching { JSONObject(body).optString("message").trim() }.getOrDefault("")
            if (raw.isEmpty()) return null
            return raw.take(90)
        }
    }

    suspend fun fetchLatestRelease(
        repoSlug: String,
        previousEtag: String? = null,
    ): ReleaseFetchResult = withContext(Dispatchers.IO) {
        val cleanedRepo = GitHubVersionComparator.normalizeRepoSlug(repoSlug)
        if (!GitHubVersionComparator.isValidRepoSlug(cleanedRepo)) {
            return@withContext ReleaseFetchResult.Failure(
                UpdaterErrorKind.NETWORK_OR_IO,
                detail = "InvalidRepo",
            )
        }

        val cleanedEtag = previousEtag?.trim()?.takeIf { it.isNotEmpty() }
        val latestUrl = "https://api.github.com/repos/$cleanedRepo/releases/latest"

        runSuspendCatching {
            val latestResp = executeGetJson(latestUrl, cleanedEtag)
            val status = latestResp.statusCode
            when {
                status == 304 -> ReleaseFetchResult.NotModified(etag = latestResp.etag ?: cleanedEtag)
                status == 401 -> ReleaseFetchResult.Failure(
                    UpdaterErrorKind.MISSING_TOKEN_OR_UNAUTHORIZED,
                    detail = formatHttpDetail(status, latestResp.safeMessage()),
                )
                status == 403 && latestResp.rateRemaining == "0" -> ReleaseFetchResult.Failure(
                    UpdaterErrorKind.RATE_LIMITED,
                    detail = formatHttpDetail(status, latestResp.safeMessage()),
                )
                status == 403 -> ReleaseFetchResult.Failure(
                    UpdaterErrorKind.MISSING_TOKEN_OR_UNAUTHORIZED,
                    detail = formatHttpDetail(status, latestResp.safeMessage()),
                )
                status == 404 -> fetchReleasesFallback(cleanedRepo)
                    ?: ReleaseFetchResult.Failure(
                        UpdaterErrorKind.NO_COMPATIBLE_ASSET,
                        detail = formatHttpDetail(status, latestResp.safeMessage()),
                    )
                status !in 200..299 -> ReleaseFetchResult.Failure(
                    UpdaterErrorKind.NETWORK_OR_IO,
                    detail = formatHttpDetail(status, latestResp.safeMessage()),
                )
                else -> {
                    val parsed = GitHubReleaseParser.parseLatestRelease(latestResp.body)
                    if (parsed != null) {
                        ReleaseFetchResult.Success(
                            release = parsed,
                            etag = latestResp.etag,
                            rawJson = latestResp.body.takeIf { it.sizeInBytes() <= MAX_CACHEABLE_RESPONSE_BYTES } ?: "",
                        )
                    } else {
                        fetchReleasesFallback(cleanedRepo)
                            ?: ReleaseFetchResult.Failure(
                                UpdaterErrorKind.NO_COMPATIBLE_ASSET,
                                detail = formatHttpDetail(status, null),
                            )
                    }
                }
            }
        }.getOrElse { exc ->
            ReleaseFetchResult.Failure(
                UpdaterErrorKind.NETWORK_OR_IO,
                detail = exc.javaClass.simpleName,
            )
        }
    }

    private fun fetchReleasesFallback(
        cleanedRepo: String,
    ): ReleaseFetchResult? {
        val listResp = runCatching {
            executeGetJson("https://api.github.com/repos/$cleanedRepo/releases?per_page=5")
        }.getOrNull() ?: return null

        if (listResp.statusCode !in 200..299) return null
        val parsed = GitHubReleaseParser.parseReleasesList(listResp.body)
        return if (parsed != null) {
            // Não gravar ETag/JSONArray de /releases?per_page=5 na cache de /releases/latest
            ReleaseFetchResult.Success(
                release = parsed,
                etag = null,
                rawJson = "",
            )
        } else {
            ReleaseFetchResult.Failure(
                UpdaterErrorKind.NO_COMPATIBLE_ASSET,
                detail = formatHttpDetail(listResp.statusCode, null),
            )
        }
    }

    /**
     * Consulta a release pública mais recente da app complementar **PureG Clean Debloat**
     * (sem exigir token GitHub), selecionando o APK de release e o ficheiro `SHA256SUMS` / `SHA256SUMS.txt`.
     */
    suspend fun fetchLatestCompanionRelease(
        repoSlug: String,
    ): ReleaseFetchResult = withContext(Dispatchers.IO) {
        val cleanedRepo = GitHubVersionComparator.normalizeRepoSlug(repoSlug)
        if (!GitHubVersionComparator.isValidRepoSlug(cleanedRepo)) {
            return@withContext ReleaseFetchResult.Failure(
                UpdaterErrorKind.NETWORK_OR_IO,
                detail = "InvalidRepo",
            )
        }

        val latestUrl = "https://api.github.com/repos/$cleanedRepo/releases/latest"
        runSuspendCatching {
            val latestResp = executeGetJson(latestUrl, previousEtag = null)
            val status = latestResp.statusCode
            when {
                status == 401 -> ReleaseFetchResult.Failure(
                    UpdaterErrorKind.MISSING_TOKEN_OR_UNAUTHORIZED,
                    detail = formatHttpDetail(status, latestResp.safeMessage()),
                )
                status == 403 && latestResp.rateRemaining == "0" -> ReleaseFetchResult.Failure(
                    UpdaterErrorKind.RATE_LIMITED,
                    detail = formatHttpDetail(status, latestResp.safeMessage()),
                )
                status == 403 -> ReleaseFetchResult.Failure(
                    UpdaterErrorKind.MISSING_TOKEN_OR_UNAUTHORIZED,
                    detail = formatHttpDetail(status, latestResp.safeMessage()),
                )
                status == 404 -> fetchCompanionReleasesFallback(cleanedRepo)
                    ?: ReleaseFetchResult.Failure(
                        UpdaterErrorKind.NO_COMPATIBLE_ASSET,
                        detail = formatHttpDetail(status, latestResp.safeMessage()),
                    )
                status !in 200..299 -> ReleaseFetchResult.Failure(
                    UpdaterErrorKind.NETWORK_OR_IO,
                    detail = formatHttpDetail(status, latestResp.safeMessage()),
                )
                else -> {
                    val parsed = GitHubReleaseParser.parseCompanionRelease(latestResp.body)
                    if (parsed != null) {
                        ReleaseFetchResult.Success(
                            release = parsed,
                            etag = latestResp.etag,
                            rawJson = "",
                        )
                    } else {
                        fetchCompanionReleasesFallback(cleanedRepo)
                            ?: ReleaseFetchResult.Failure(
                                UpdaterErrorKind.NO_COMPATIBLE_ASSET,
                                detail = formatHttpDetail(status, null),
                            )
                    }
                }
            }
        }.getOrElse { exc ->
            ReleaseFetchResult.Failure(
                UpdaterErrorKind.NETWORK_OR_IO,
                detail = exc.javaClass.simpleName,
            )
        }
    }

    private fun fetchCompanionReleasesFallback(
        cleanedRepo: String,
    ): ReleaseFetchResult? {
        val listResp = runCatching {
            executeGetJson("https://api.github.com/repos/$cleanedRepo/releases?per_page=5")
        }.getOrNull() ?: return null

        if (listResp.statusCode !in 200..299) return null
        val parsed = GitHubReleaseParser.parseCompanionReleasesList(listResp.body)
        return if (parsed != null) {
            ReleaseFetchResult.Success(release = parsed, etag = null, rawJson = "")
        } else {
            ReleaseFetchResult.Failure(
                UpdaterErrorKind.NO_COMPATIBLE_ASSET,
                detail = formatHttpDetail(listResp.statusCode, null),
            )
        }
    }

    private fun executeGetJson(urlString: String, previousEtag: String? = null): JsonHttpResponse {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", GITHUB_API_VERSION)
            setRequestProperty("User-Agent", USER_AGENT)
            if (!previousEtag.isNullOrEmpty()) {
                setRequestProperty("If-None-Match", previousEtag)
            }
        }

        try {
            val status = conn.responseCode
            val rateRemaining = conn.getHeaderField("X-RateLimit-Remaining")
            val etag = conn.getHeaderField("ETag")?.trim()?.takeIf { it.isNotEmpty() }
            val body = if (status in 200..299) {
                io.pureg.launcher.core.network.BoundedHttpReader.readBoundedUtf8(
                    conn,
                    MAX_JSON_RESPONSE_BYTES,
                ).orEmpty()
            } else {
                conn.errorStream?.bufferedReader()?.use { reader ->
                    val buf = CharArray(4096)
                    val sb = StringBuilder()
                    while (sb.length < 16_384) {
                        val n = reader.read(buf)
                        if (n <= 0) break
                        sb.append(buf, 0, n.coerceAtMost(16_384 - sb.length))
                    }
                    sb.toString()
                }.orEmpty()
            }
            return JsonHttpResponse(
                statusCode = status,
                rateRemaining = rateRemaining,
                etag = etag,
                body = body,
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun String.sizeInBytes(): Int = toByteArray(Charsets.UTF_8).size

    suspend fun downloadAsset(
        asset: GitHubReleaseAsset,
        destFile: File,
        onProgress: (Int) -> Unit,
        onDownloadProgress: ((DownloadProgress) -> Unit)? = null,
        onPhaseChange: ((UpdatePhase) -> Unit)? = null,
        requireSha256: Boolean = false,
    ): AssetDownloadResult = withContext(Dispatchers.IO) {
        if (!asset.apiUrl.startsWith("https://")) {
            return@withContext AssetDownloadResult.Failure(UpdaterErrorKind.NETWORK_OR_IO)
        }

        val partFile = File(destFile.parentFile, "${destFile.name}.part")
        destFile.parentFile?.mkdirs()
        partFile.delete()

        if (asset.sizeBytes > 0L) {
            val storageDir = destFile.parentFile ?: destFile
            val usable = storageDir.usableSpace
            if (usable > 0L && usable < asset.sizeBytes * 2L) {
                return@withContext AssetDownloadResult.Failure(
                    UpdaterErrorKind.NETWORK_OR_IO,
                    detail = "InsufficientStorage",
                )
            }
        }

        runSuspendCatching {
            var currentUrl = asset.apiUrl
            var activeConnection: HttpURLConnection? = null
            try {
                for (hop in 0 until MAX_REDIRECTS) {
                    currentCoroutineContext().ensureActive()
                    val url = URL(currentUrl)
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        instanceFollowRedirects = false
                        connectTimeout = CONNECT_TIMEOUT_MS
                        readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                        setRequestProperty("User-Agent", USER_AGENT)
                        if (url.host.equals("api.github.com", ignoreCase = true)) {
                            setRequestProperty("Accept", "application/octet-stream")
                            setRequestProperty("X-GitHub-Api-Version", GITHUB_API_VERSION)
                        }
                    }

                    val code = try {
                        conn.responseCode
                    } catch (t: Throwable) {
                        conn.disconnect()
                        throw t
                    }
                    if (code in setOf(301, 302, 303, 307, 308)) {
                        val location = try {
                            conn.getHeaderField("Location").orEmpty().trim()
                        } finally {
                            conn.disconnect()
                        }
                        if (!location.startsWith("https://")) {
                            return@runSuspendCatching AssetDownloadResult.Failure(
                                UpdaterErrorKind.NETWORK_OR_IO,
                                detail = "HTTP $code redirect",
                            )
                        }
                        currentUrl = location
                        continue
                    }

                    activeConnection = conn
                    break
                }

                val conn = activeConnection
                    ?: return@runSuspendCatching AssetDownloadResult.Failure(
                        UpdaterErrorKind.NETWORK_OR_IO,
                        detail = "TooManyRedirects",
                    )

                val status = conn.responseCode
                when {
                    status == 401 || status == 403 ->
                        return@runSuspendCatching AssetDownloadResult.Failure(
                            UpdaterErrorKind.MISSING_TOKEN_OR_UNAUTHORIZED,
                            detail = "HTTP $status",
                        )
                    status !in 200..299 ->
                        return@runSuspendCatching AssetDownloadResult.Failure(
                            UpdaterErrorKind.NETWORK_OR_IO,
                            detail = "HTTP $status",
                        )
                }

                conn.inputStream.use { input ->
                    copyAndVerifyAssetStream(
                        input = input,
                        asset = asset,
                        httpContentLength = conn.contentLengthLong,
                        partFile = partFile,
                        destFile = destFile,
                        onProgress = onProgress,
                        onDownloadProgress = onDownloadProgress,
                        onPhaseChange = onPhaseChange,
                        requireSha256 = requireSha256,
                    )
                }
            } finally {
                activeConnection?.disconnect()
            }
        }.getOrElse { exc ->
            partFile.delete()
            AssetDownloadResult.Failure(
                UpdaterErrorKind.NETWORK_OR_IO,
                detail = exc.javaClass.simpleName,
            )
        }
    }

    internal suspend fun copyAndVerifyAssetStream(
        input: java.io.InputStream,
        asset: GitHubReleaseAsset,
        httpContentLength: Long,
        partFile: File,
        destFile: File,
        onProgress: (Int) -> Unit = {},
        onDownloadProgress: ((DownloadProgress) -> Unit)? = null,
        onPhaseChange: ((UpdatePhase) -> Unit)? = null,
        requireSha256: Boolean = false,
        checksumFetcher: ((String) -> Result<String>)? = null,
    ): AssetDownloadResult {
        val contentLength = httpContentLength.takeIf { it > 0L } ?: asset.sizeBytes
        val digest = MessageDigest.getInstance("SHA-256")
        var bytesCopied = 0L
        var lastReportedPercent = -1
        var lastStatsNanos = System.nanoTime()
        val startNanos = lastStatsNanos
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)

        FileOutputStream(partFile).use { output ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read < 0) break
                output.write(buffer, 0, read)
                digest.update(buffer, 0, read)
                bytesCopied += read
                val nowNanos = System.nanoTime()
                val pct = if (contentLength > 0L) {
                    ((bytesCopied * 100L) / contentLength).toInt().coerceIn(0, 100)
                } else {
                    lastReportedPercent.coerceAtLeast(0)
                }
                val percentChanged = contentLength > 0L && pct != lastReportedPercent
                val statsIntervalElapsed = (nowNanos - lastStatsNanos) >= 250_000_000L
                if (percentChanged || statsIntervalElapsed) {
                    val elapsedSec = ((nowNanos - startNanos).coerceAtLeast(1L)) / 1_000_000_000.0
                    val speedBytesPerSec = (bytesCopied / elapsedSec).toLong().coerceAtLeast(0L)
                    if (percentChanged) {
                        lastReportedPercent = pct
                        onProgress(pct)
                    }
                    lastStatsNanos = nowNanos
                    onDownloadProgress?.invoke(
                        DownloadProgress(
                            percent = pct,
                            downloadedBytes = bytesCopied,
                            totalBytes = contentLength.coerceAtLeast(0L),
                            speedBytesPerSec = speedBytesPerSec,
                        ),
                    )
                }
            }
            output.flush()
        }

        if (bytesCopied <= 0L) {
            partFile.delete()
            return AssetDownloadResult.Failure(
                UpdaterErrorKind.NETWORK_OR_IO,
                detail = "EmptyBody",
            )
        }

        if (!isDownloadSizeComplete(
                bytesCopied = bytesCopied,
                httpContentLength = httpContentLength,
                expectedAssetSizeBytes = asset.sizeBytes,
            )
        ) {
            partFile.delete()
            return AssetDownloadResult.Failure(
                UpdaterErrorKind.NETWORK_OR_IO,
                detail = "TruncatedDownload",
            )
        }

        val totalElapsedSec = ((System.nanoTime() - startNanos).coerceAtLeast(1L)) / 1_000_000_000.0
        onDownloadProgress?.invoke(
            DownloadProgress(
                percent = 100,
                downloadedBytes = bytesCopied,
                totalBytes = contentLength.takeIf { it > 0L } ?: bytesCopied,
                speedBytesPerSec = (bytesCopied / totalElapsedSec).toLong().coerceAtLeast(0L),
            ),
        )
        onPhaseChange?.invoke(UpdatePhase.VERIFYING_SHA256)

        val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
        when (val shaLookup = resolveExpectedSha256(asset, checksumFetcher = checksumFetcher)) {
            is ChecksumLookupResult.NetworkOrIoError -> {
                // Fail-closed: se a release declarou checksumUrl mas falhou rede/IO, aborta.
                partFile.delete()
                return AssetDownloadResult.Failure(
                    UpdaterErrorKind.NETWORK_OR_IO,
                    detail = shaLookup.detail,
                )
            }
            is ChecksumLookupResult.Found -> {
                if (actualSha256 != shaLookup.sha256Hex) {
                    partFile.delete()
                    return AssetDownloadResult.Failure(UpdaterErrorKind.SHA256_MISMATCH)
                }
            }
            ChecksumLookupResult.NotPublished -> {
                if (requireSha256) {
                    // Fail-closed na auto-transferência: sem SHA-256 publicado, rejeita o pacote.
                    partFile.delete()
                    return AssetDownloadResult.Failure(UpdaterErrorKind.SHA256_MISSING)
                }
                // Release manual sem hash publicado: a verificação criptográfica do certificado
                // em ApkSelfInstaller garante a integridade final do APK.
            }
        }

        if (destFile.exists()) {
            destFile.delete()
        }
        if (!partFile.renameTo(destFile)) {
            partFile.copyTo(destFile, overwrite = true)
            partFile.delete()
        }
        onProgress(100)
        return AssetDownloadResult.Success(file = destFile, sha256Hex = actualSha256)
    }

    internal fun isDownloadSizeComplete(
        bytesCopied: Long,
        httpContentLength: Long,
        expectedAssetSizeBytes: Long,
    ): Boolean {
        if (bytesCopied <= 0L) return false
        if (httpContentLength > 0L && bytesCopied != httpContentLength) return false
        if (expectedAssetSizeBytes > 0L && bytesCopied != expectedAssetSizeBytes) return false
        return true
    }

    internal sealed interface ChecksumLookupResult {
        data class Found(val sha256Hex: String) : ChecksumLookupResult
        data object NotPublished : ChecksumLookupResult
        data class NetworkOrIoError(val detail: String) : ChecksumLookupResult
    }

    /**
     * Resolve o hash esperado do APK com política fail-closed quando existe `checksumUrl`:
     * se a transferência de `SHA256SUMS` falhar por rede/IO/HTTP, devolve [ChecksumLookupResult.NetworkOrIoError]
     * em vez de prosseguir sem validação de hash.
     */
    internal fun resolveExpectedSha256(
        asset: GitHubReleaseAsset,
        checksumFetcher: ((String) -> Result<String>)? = null,
    ): ChecksumLookupResult {
        asset.expectedSha256?.lowercase()?.let { return ChecksumLookupResult.Found(it) }
        val checksumUrl = asset.checksumUrl ?: return ChecksumLookupResult.NotPublished
        if (!checksumUrl.startsWith("https://")) {
            return ChecksumLookupResult.NetworkOrIoError("InvalidChecksumUrl")
        }
        val fetched = if (checksumFetcher != null) {
            checksumFetcher(checksumUrl)
        } else {
            runCatching {
                val conn = openHttpsAssetConnection(
                    initialUrl = checksumUrl,
                    readTimeoutMs = READ_TIMEOUT_MS,
                ) ?: throw java.io.IOException("ChecksumRedirectFailed")
                try {
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        throw java.io.IOException("ChecksumHTTP $code")
                    }
                    val declaredLength = conn.contentLengthLong
                    if (declaredLength > MAX_CHECKSUM_BYTES) {
                        throw java.io.IOException("ChecksumTooLarge")
                    }
                    io.pureg.launcher.core.network.BoundedHttpReader.readBoundedUtf8(
                        conn,
                        MAX_CHECKSUM_BYTES,
                    ) ?: throw java.io.IOException("ChecksumReadFailed")
                } finally {
                    conn.disconnect()
                }
            }
        }
        val checksumBody = fetched.getOrElse { exc ->
            return ChecksumLookupResult.NetworkOrIoError(exc.message ?: exc.javaClass.simpleName)
        }
        val parsed = GitHubReleaseParser.extractSha256FromChecksumFile(checksumBody, asset.name)
        return if (parsed != null) {
            ChecksumLookupResult.Found(parsed)
        } else {
            ChecksumLookupResult.NotPublished
        }
    }

    /**
     * Abre uma ligação HTTPS de asset GitHub seguindo redirects 3xx manualmente.
     */
    private fun openHttpsAssetConnection(
        initialUrl: String,
        readTimeoutMs: Int,
    ): HttpURLConnection? {
        var currentUrl = initialUrl
        for (hop in 0 until MAX_REDIRECTS) {
            val url = URL(currentUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = readTimeoutMs
                setRequestProperty("User-Agent", USER_AGENT)
                if (url.host.equals("api.github.com", ignoreCase = true)) {
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("X-GitHub-Api-Version", GITHUB_API_VERSION)
                }
            }
            val code = try {
                conn.responseCode
            } catch (t: Throwable) {
                conn.disconnect()
                throw t
            }
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = try {
                    conn.getHeaderField("Location").orEmpty().trim()
                } finally {
                    conn.disconnect()
                }
                if (!location.startsWith("https://")) return null
                currentUrl = location
                continue
            }
            return conn
        }
        return null
    }

    private fun formatHttpDetail(status: Int, message: String?): String {
        return if (message.isNullOrBlank()) "HTTP $status" else "HTTP $status: $message"
    }

    companion object {
        private const val GITHUB_API_VERSION = "2022-11-28"
        private const val USER_AGENT = "PureGLauncher-Updater"
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 15_000
        private const val DOWNLOAD_READ_TIMEOUT_MS = 60_000
        private const val MAX_REDIRECTS = 4
        private const val MAX_CHECKSUM_BYTES = 64 * 1024
        private const val MAX_JSON_RESPONSE_BYTES = 512 * 1024

        /** Corpos maiores não são cacheados para ETag (continuam a funcionar sem cache). */
        private const val MAX_CACHEABLE_RESPONSE_BYTES = UpdateCheckStateStore.MAX_BODY_BYTES
    }
}
