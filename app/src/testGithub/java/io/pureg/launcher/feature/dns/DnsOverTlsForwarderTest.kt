package io.pureg.launcher.feature.dns

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class DnsOverTlsForwarderTest {

    private fun buildSampleQuery(txId0: Byte, txId1: Byte, label: String): ByteArray {
        val labelBytes = label.toByteArray(Charsets.US_ASCII)
        // Header 12 bytes + QNAME (<len>label + com + 0) + QTYPE(2) + QCLASS(2)
        val out = ByteArray(12 + 1 + labelBytes.size + 4 + 1 + 4)
        out[0] = txId0
        out[1] = txId1
        out[2] = 0x01; out[3] = 0x00 // RD=1
        out[5] = 0x01 // QDCOUNT = 1
        var idx = 12
        out[idx++] = labelBytes.size.toByte()
        System.arraycopy(labelBytes, 0, out, idx, labelBytes.size)
        idx += labelBytes.size
        out[idx++] = 3
        out[idx++] = 'c'.code.toByte()
        out[idx++] = 'o'.code.toByte()
        out[idx++] = 'm'.code.toByte()
        out[idx++] = 0
        out[idx++] = 0; out[idx++] = 1 // A
        out[idx++] = 0; out[idx] = 1 // IN
        return out
    }

    private fun buildSampleResponse(query: ByteArray, ttlSeconds: Int): ByteArray {
        // Query + Answer RR (pointer 0xC00C + TYPE A + CLASS IN + TTL(4) + RDLENGTH 4 + 1.2.3.4)
        val out = ByteArray(query.size + 16)
        System.arraycopy(query, 0, out, 0, query.size)
        out[2] = 0x81.toByte(); out[3] = 0x80.toByte() // QR=1, RA=1, NOERROR
        out[7] = 0x01 // ANCOUNT = 1
        var idx = query.size
        out[idx++] = 0xC0.toByte(); out[idx++] = 0x0C // pointer to question QNAME
        out[idx++] = 0; out[idx++] = 1 // TYPE A
        out[idx++] = 0; out[idx++] = 1 // CLASS IN
        out[idx++] = ((ttlSeconds ushr 24) and 0xFF).toByte()
        out[idx++] = ((ttlSeconds ushr 16) and 0xFF).toByte()
        out[idx++] = ((ttlSeconds ushr 8) and 0xFF).toByte()
        out[idx++] = (ttlSeconds and 0xFF).toByte()
        out[idx++] = 0; out[idx++] = 4 // RDLENGTH = 4
        out[idx++] = 1; out[idx++] = 2; out[idx++] = 3; out[idx] = 4
        return out
    }

    @Test
    fun `cache DNS respeita TTL e reescreve Transaction ID entre pedidos`() = runTest {
        var nowMs = 10_000L
        val transportCalls = AtomicInteger(0)
        val fakeTransport = object : DoTTransport {
            override fun exchange(hostname: String, queryPayload: ByteArray): ByteArray {
                transportCalls.incrementAndGet()
                return buildSampleResponse(queryPayload, ttlSeconds = 30)
            }

            override fun close() = Unit
        }
        val forwarder = DnsOverTlsForwarder(
            maxConcurrentQueries = 6,
            maxCacheEntries = 256,
            nowMillisProvider = { nowMs },
            transport = fakeTransport,
        )

        val q1 = buildSampleQuery(0x11, 0x22, "tmdb")
        val r1 = forwarder.forward("dns.adguard-dns.com", q1)!!
        assertEquals(1, transportCalls.get())
        assertEquals(0x11.toByte(), r1[0])
        assertEquals(0x22.toByte(), r1[1])

        // Segundo pedido com TX ID diferente dentro do TTL (30s) acerta na cache
        nowMs += 15_000L
        val q2 = buildSampleQuery(0x77.toByte(), 0x88.toByte(), "tmdb")
        val r2 = forwarder.forward("dns.adguard-dns.com", q2)!!
        assertEquals(1, transportCalls.get())
        assertEquals(0x77.toByte(), r2[0])
        assertEquals(0x88.toByte(), r2[1])
        assertArrayEquals(
            r1.copyOfRange(2, r1.size),
            r2.copyOfRange(2, r2.size),
        )

        // Após expirar TTL (30s), volta a consultar upstream
        nowMs += 20_000L
        assertNull(forwarder.resolveCachedOrNull("dns.adguard-dns.com", q2))
        forwarder.forward("dns.adguard-dns.com", q2)
        assertEquals(2, transportCalls.get())
    }

    @Test
    fun `semaforo limita concorrencia DoT ao maximo configurado e LRU respeita capacidade`() = runTest {
        val active = AtomicInteger(0)
        val maxObserved = AtomicInteger(0)
        val fakeTransport = object : DoTTransport {
            override fun exchange(hostname: String, queryPayload: ByteArray): ByteArray {
                val cur = active.incrementAndGet()
                maxObserved.updateAndGet { prev -> maxOf(prev, cur) }
                Thread.sleep(25L)
                active.decrementAndGet()
                return buildSampleResponse(queryPayload, ttlSeconds = 120)
            }

            override fun close() = Unit
        }
        val forwarder = DnsOverTlsForwarder(
            maxConcurrentQueries = 6,
            maxCacheEntries = 4,
            nowMillisProvider = { 1_000L },
            transport = fakeTransport,
        )

        val jobs = (1..16).map { i ->
            async(kotlinx.coroutines.Dispatchers.IO) {
                val q = buildSampleQuery(0x01, i.toByte(), "host$i")
                forwarder.forward("dns.adguard-dns.com", q)
            }
        }
        jobs.awaitAll()

        assertTrue("Concorrência máxima observada não pode exceder 6", maxObserved.get() <= 6)
        assertEquals("Cache LRU deve limitar a 4 entradas", 4, forwarder.cacheSize())
    }
}
