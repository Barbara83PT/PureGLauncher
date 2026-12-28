package io.pureg.launcher.feature.wallpaper.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.Socket
import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicLong

class LocalPhotoUploadServerTest {

    private suspend fun awaitWaitingUrl(server: LocalPhotoUploadServer): String {
        repeat(60) {
            val st = server.state.value
            if (st is UploadServerState.Waiting) return st.url
            delay(25L)
        }
        throw AssertionError("Servidor não entrou em Waiting: ${server.state.value}")
    }

    @Test
    fun `socket preconnect ocioso nao bloqueia outros clientes e expira no timeout curto de cabecalhos`() = runBlocking {
        val server = LocalPhotoUploadServer(
            appContext = null,
            onPhotoProcessed = {},
            localIpProvider = { "127.0.0.1" },
            preferredPort = 0,
            bindAddress = InetAddress.getLoopbackAddress(),
            headerTimeoutMs = 350,
            bodyTimeoutMs = 2_000,
            maxConcurrentClients = 4,
            photoStreamProcessor = {
                CustomPhotoProcessor.ProcessResult.Failure(CustomPhotoProcessor.ErrorReason.DECODE_FAILED)
            },
        )
        try {
            server.start()
            val url = awaitWaitingUrl(server)
            val uri = URI(url)
            val port = uri.port
            val query = uri.rawQuery

            // 1. Cliente 1 abre ligação TCP ociosa (browser preconnect) e não envia nada
            val idleSocket = Socket(InetAddress.getLoopbackAddress(), port)
            try {
                // 2. Cliente 2 faz GET imediatamente e tem de receber 200 OK sem esperar pelo timeout do cliente 1
                val startNs = System.nanoTime()
                Socket(InetAddress.getLoopbackAddress(), port).use { activeSocket ->
                    activeSocket.soTimeout = 2_000
                    val out = activeSocket.getOutputStream()
                    out.write("GET /?$query HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
                    out.flush()
                    val statusLine = BufferedReader(InputStreamReader(activeSocket.getInputStream())).readLine()
                    assertTrue("Esperado 200 OK, obtido: $statusLine", statusLine?.startsWith("HTTP/1.1 200") == true)
                }
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                assertTrue("Cliente ativo ficou bloqueado pelo socket ocioso (${elapsedMs}ms)", elapsedMs < 1_500L)

                // 3. O socket ocioso é fechado pelo servidor após headerTimeoutMs (350ms)
                idleSocket.soTimeout = 2_500
                val eof = idleSocket.getInputStream().read()
                assertEquals("Socket ocioso devia ser fechado pelo timeout curto", -1, eof)
            } finally {
                runCatching { idleSocket.close() }
            }
        } finally {
            server.stop()
        }
    }

    @Test
    fun `POST upload valido aplica foto e encerra servidor automaticamente`() = runBlocking {
        val appliedTimestamp = AtomicLong(0L)
        val server = LocalPhotoUploadServer(
            appContext = null,
            onPhotoProcessed = { result -> appliedTimestamp.set(result.updatedAtMillis) },
            localIpProvider = { "127.0.0.1" },
            preferredPort = 0,
            bindAddress = InetAddress.getLoopbackAddress(),
            headerTimeoutMs = 1_000,
            bodyTimeoutMs = 2_000,
            maxConcurrentClients = 4,
            photoStreamProcessor = { input ->
                val bytes = input.readBytes()
                if (bytes.size == 4) {
                    CustomPhotoProcessor.ProcessResult.Success(
                        file = java.io.File("custom_photo.webp"),
                        updatedAtMillis = 123_456_789L,
                        topLuma = 0.5f,
                        bottomLuma = 0.4f,
                    )
                } else {
                    CustomPhotoProcessor.ProcessResult.Failure(CustomPhotoProcessor.ErrorReason.DECODE_FAILED)
                }
            },
        )
        try {
            server.start()
            val url = awaitWaitingUrl(server)
            val uri = URI(url)
            val port = uri.port
            val query = uri.rawQuery

            Socket(InetAddress.getLoopbackAddress(), port).use { sock ->
                sock.soTimeout = 2_000
                val out = sock.getOutputStream()
                val req = "POST /upload?$query HTTP/1.1\r\nHost: 127.0.0.1\r\nContent-Length: 4\r\nConnection: close\r\n\r\n"
                out.write(req.toByteArray(StandardCharsets.ISO_8859_1))
                out.write(byteArrayOf(1, 2, 3, 4))
                out.flush()
                val statusLine = BufferedReader(InputStreamReader(sock.getInputStream())).readLine()
                assertTrue("Esperado 200 OK no upload, obtido: $statusLine", statusLine?.startsWith("HTTP/1.1 200") == true)
            }

            assertEquals(123_456_789L, appliedTimestamp.get())
            assertEquals(UploadServerState.Applied(123_456_789L), server.state.value)
        } finally {
            server.stop()
        }
    }
}
