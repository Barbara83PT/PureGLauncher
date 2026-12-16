package io.pureg.launcher.feature.dns

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Arrays
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

internal interface DoTTransport {
    fun exchange(hostname: String, queryPayload: ByteArray): ByteArray?
    fun close()
}

internal data class CachedDnsResponse(
    val wireResponse: ByteArray,
    val expiresAtMillis: Long,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CachedDnsResponse) return false
        return expiresAtMillis == other.expiresAtMillis && wireResponse.contentEquals(other.wireResponse)
    }

    override fun hashCode(): Int {
        var result = wireResponse.contentHashCode()
        result = 31 * result + expiresAtMillis.hashCode()
        return result
    }
}

internal class DnsQueryKey(
    val hostname: String,
    val questionBytesWithoutTxId: ByteArray,
) {
    private val cachedHash: Int = 31 * hostname.hashCode() + questionBytesWithoutTxId.contentHashCode()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DnsQueryKey) return false
        return hostname == other.hostname &&
            questionBytesWithoutTxId.contentEquals(other.questionBytesWithoutTxId)
    }

    override fun hashCode(): Int = cachedHash
}

/**
 * Encaminhador DNS-over-TLS otimizado (flavor `github` — [PERF-03]):
 * - Limita consultas concorrentes via [Semaphore] (`permits = 6`), evitando rajadas de handshakes TLS;
 * - Mantém cache LRU em memória (256 entradas) com respeito ao TTL mínimo dos registos DNS;
 * - Reutiliza ligação DoT persistente (`Mutex`-protegida) com reconexão automática em falha/EOF.
 */
internal class DnsOverTlsForwarder(
    maxConcurrentQueries: Int = MAX_CONCURRENT_QUERIES,
    private val maxCacheEntries: Int = MAX_CACHE_ENTRIES,
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val transport: DoTTransport,
) {
    constructor(
        protectSocket: (Socket) -> Unit,
        maxConcurrentQueries: Int = MAX_CONCURRENT_QUERIES,
        maxCacheEntries: Int = MAX_CACHE_ENTRIES,
    ) : this(
        maxConcurrentQueries = maxConcurrentQueries,
        maxCacheEntries = maxCacheEntries,
        nowMillisProvider = { System.currentTimeMillis() },
        transport = PersistentSslDoTTransport(protectSocket = protectSocket),
    )

    private val inFlightSemaphore = Semaphore(permits = maxConcurrentQueries)
    private val cacheLock = Any()
    private val responseCache = object : LinkedHashMap<DnsQueryKey, CachedDnsResponse>(
        maxCacheEntries.coerceAtLeast(16),
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<DnsQueryKey, CachedDnsResponse>?): Boolean {
            return size > maxCacheEntries
        }
    }

    fun resolveCachedOrNull(hostname: String, queryPayload: ByteArray): ByteArray? {
        val key = buildQueryKey(hostname, queryPayload) ?: return null
        val now = nowMillisProvider()
        val cached = synchronized(cacheLock) {
            val entry = responseCache[key] ?: return@synchronized null
            if (now >= entry.expiresAtMillis) {
                responseCache.remove(key)
                return@synchronized null
            }
            entry.wireResponse
        } ?: return null

        return rewriteTransactionId(cached, queryPayload)
    }

    suspend fun forward(hostname: String, queryPayload: ByteArray): ByteArray? {
        resolveCachedOrNull(hostname, queryPayload)?.let { return it }

        val key = buildQueryKey(hostname, queryPayload)
        return inFlightSemaphore.withPermit {
            // Nova verificação após adquirir vaga para coalescer rajadas paralelas pelo mesmo domínio.
            resolveCachedOrNull(hostname, queryPayload)?.let { return@withPermit it }

            val response = try {
                transport.exchange(hostname, queryPayload)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            } ?: return@withPermit null

            if (key != null && isCacheableResponse(response)) {
                val ttlSeconds = extractMinimumAnswerTtlSeconds(response)
                val expiresAt = nowMillisProvider() + (ttlSeconds.toLong() * 1000L)
                synchronized(cacheLock) {
                    responseCache[key] = CachedDnsResponse(
                        wireResponse = response.copyOf(),
                        expiresAtMillis = expiresAt,
                    )
                }
            }
            response
        }
    }

    fun clearCache() {
        synchronized(cacheLock) {
            responseCache.clear()
        }
    }

    fun close() {
        clearCache()
        transport.close()
    }

    internal fun cacheSize(): Int = synchronized(cacheLock) { responseCache.size }

    companion object {
        const val MAX_CONCURRENT_QUERIES = 6
        const val MAX_CACHE_ENTRIES = 256
        private const val MIN_TTL_SECONDS = 15
        private const val DEFAULT_TTL_SECONDS = 60
        private const val MAX_TTL_SECONDS = 3600

        internal fun buildQueryKey(hostname: String, queryPayload: ByteArray): DnsQueryKey? {
            if (queryPayload.size <= 12) return null
            // Ignora os primeiros 2 bytes (Transaction ID), preservando cabeçalho + secção Question.
            val withoutTxId = Arrays.copyOfRange(queryPayload, 2, queryPayload.size)
            return DnsQueryKey(hostname = hostname, questionBytesWithoutTxId = withoutTxId)
        }

        internal fun rewriteTransactionId(cachedWire: ByteArray, queryPayload: ByteArray): ByteArray? {
            if (cachedWire.size < 12 || queryPayload.size < 2) return null
            val copy = cachedWire.copyOf()
            copy[0] = queryPayload[0]
            copy[1] = queryPayload[1]
            return copy
        }

        internal fun isCacheableResponse(response: ByteArray): Boolean {
            if (response.size < 12) return false
            val flags = ((response[2].toInt() and 0xFF) shl 8) or (response[3].toInt() and 0xFF)
            val isResponse = (flags and 0x8000) != 0
            val rcode = flags and 0x000F
            // Cacheia NOERROR (0) e NXDOMAIN (3); nunca SERVFAIL (2) ou REFUSED (5).
            return isResponse && (rcode == 0 || rcode == 3)
        }

        internal fun extractMinimumAnswerTtlSeconds(response: ByteArray): Int {
            if (response.size < 12) return DEFAULT_TTL_SECONDS
            val qdCount = ((response[4].toInt() and 0xFF) shl 8) or (response[5].toInt() and 0xFF)
            val anCount = ((response[6].toInt() and 0xFF) shl 8) or (response[7].toInt() and 0xFF)
            var offset = 12

            repeat(qdCount) {
                offset = skipDnsName(response, offset) ?: return DEFAULT_TTL_SECONDS
                if (offset + 4 > response.size) return DEFAULT_TTL_SECONDS
                offset += 4 // QTYPE + QCLASS
            }

            if (anCount <= 0) return MIN_TTL_SECONDS
            var minTtl = Int.MAX_VALUE
            repeat(anCount) {
                offset = skipDnsName(response, offset) ?: return@repeat
                if (offset + 10 > response.size) return@repeat
                val ttl = ((response[offset + 4].toInt() and 0xFF) shl 24) or
                    ((response[offset + 5].toInt() and 0xFF) shl 16) or
                    ((response[offset + 6].toInt() and 0xFF) shl 8) or
                    (response[offset + 7].toInt() and 0xFF)
                val rdLength = ((response[offset + 8].toInt() and 0xFF) shl 8) or
                    (response[offset + 9].toInt() and 0xFF)
                offset += 10 + rdLength
                if (ttl > 0 && ttl < minTtl) {
                    minTtl = ttl
                }
            }
            if (minTtl == Int.MAX_VALUE) return MIN_TTL_SECONDS
            return minTtl.coerceIn(MIN_TTL_SECONDS, MAX_TTL_SECONDS)
        }

        private fun skipDnsName(packet: ByteArray, startOffset: Int): Int? {
            var offset = startOffset
            var guard = 0
            while (offset < packet.size && guard < 128) {
                guard += 1
                val len = packet[offset].toInt() and 0xFF
                when {
                    len == 0 -> return offset + 1
                    (len and 0xC0) == 0xC0 -> {
                        if (offset + 2 > packet.size) return null
                        return offset + 2
                    }
                    else -> offset += 1 + len
                }
            }
            return null
        }
    }
}

/**
 * Transporte DoT persistente com reconexão automática após EOF/timeout, evitando um novo
 * handshake TLS por cada consulta DNS.
 */
internal class PersistentSslDoTTransport(
    private val protectSocket: (Socket) -> Unit,
    private val dotPort: Int = DOT_PORT,
    private val timeoutMs: Int = DOT_TIMEOUT_MS,
) : DoTTransport {
    private val ioLock = Any()
    private var activeHost: String? = null
    private var activeSocket: SSLSocket? = null
    private var activeOut: DataOutputStream? = null
    private var activeIn: DataInputStream? = null

    override fun exchange(hostname: String, queryPayload: ByteArray): ByteArray? {
        synchronized(ioLock) {
            repeat(2) { attempt ->
                try {
                    ensureConnectedLocked(hostname)
                    val out = activeOut ?: throw IOException("Stream DoT de saída indisponível")
                    val input = activeIn ?: throw IOException("Stream DoT de entrada indisponível")
                    out.writeShort(queryPayload.size)
                    out.write(queryPayload)
                    out.flush()

                    val responseLen = input.readUnsignedShort()
                    if (responseLen <= 0 || responseLen > MAX_DNS_TCP_LEN) {
                        closeSocketLocked()
                        return null
                    }
                    return ByteArray(responseLen).also { input.readFully(it) }
                } catch (e: Exception) {
                    closeSocketLocked()
                    if (attempt > 0) return null
                }
            }
            return null
        }
    }

    override fun close() {
        synchronized(ioLock) {
            closeSocketLocked()
        }
    }

    private fun ensureConnectedLocked(hostname: String) {
        val current = activeSocket
        if (current != null &&
            activeHost == hostname &&
            !current.isClosed &&
            current.isConnected
        ) {
            return
        }
        closeSocketLocked()

        val rawSocket = Socket()
        protectSocket(rawSocket)
        rawSocket.tcpNoDelay = true
        rawSocket.keepAlive = true
        rawSocket.soTimeout = timeoutMs
        rawSocket.connect(InetSocketAddress(hostname, dotPort), timeoutMs)

        val sslSocket = (SSLSocketFactory.getDefault() as SSLSocketFactory)
            .createSocket(rawSocket, hostname, dotPort, true) as SSLSocket
        sslSocket.soTimeout = timeoutMs
        sslSocket.sslParameters = sslSocket.sslParameters.apply {
            endpointIdentificationAlgorithm = "HTTPS"
        }
        sslSocket.startHandshake()

        activeHost = hostname
        activeSocket = sslSocket
        activeOut = DataOutputStream(sslSocket.outputStream)
        activeIn = DataInputStream(sslSocket.inputStream)
    }

    private fun closeSocketLocked() {
        runCatching { activeSocket?.close() }
        activeSocket = null
        activeOut = null
        activeIn = null
        activeHost = null
    }

    companion object {
        private const val DOT_PORT = 853
        private const val DOT_TIMEOUT_MS = 5_000
        private const val MAX_DNS_TCP_LEN = 4096
    }
}
