package io.pureg.launcher.feature.updater

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Servidor HTTP temporário na rede local para permitir colar o token GitHub PAT
 * a partir do navegador do telemóvel, protegido por PIN efémero de 6 dígitos.
 * Suporta múltiplas ligações simultâneas do navegador sem bloquear em sockets de pré-ligação.
 */
class LocalTokenBridgeServer(
    private val scope: CoroutineScope,
    private val onTokenReceived: suspend (String) -> SubmitResult,
    private val onBridgeStopped: () -> Unit,
) {
    data class BridgeUiCopy(
        val pageTitle: String,
        val pageSubtitle: String,
        val pinLabel: String,
        val tokenLabel: String,
        val submitLabel: String,
        val successMessage: String,
        val invalidPinMessage: String,
        val emptyTokenMessage: String,
        val saveFailedMessageFormat: String,
    )

    data class SubmitResult(
        val accepted: Boolean,
        val detail: String? = null,
    )

    data class StartInfo(
        val port: Int,
        val pinCode: String,
        val accessUrls: List<String>,
    )

    private val sessionCounter = AtomicLong(0L)

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var acceptJob: Job? = null

    fun start(copy: BridgeUiCopy): StartInfo? {
        stop()
        val socket = runCatching { ServerSocket(0) }.getOrNull() ?: return null
        val sessionId = sessionCounter.incrementAndGet()
        val port = socket.localPort
        val pin = "%06d".format(Locale.US, SecureRandom().nextInt(1_000_000))
        val urls = findLanIpv4Addresses().map { ip -> "http://$ip:$port" }

        serverSocket = socket
        acceptJob = scope.launch(Dispatchers.IO) {
            val failedAttempts = AtomicInteger(0)
            val finished = AtomicBoolean(false)
            val lastActivityMs = AtomicLong(System.currentTimeMillis())
            val idleWatchdog = launch(Dispatchers.IO) {
                while (isActive && !socket.isClosed && !finished.get()) {
                    kotlinx.coroutines.delay(IDLE_CHECK_INTERVAL_MS)
                    if (System.currentTimeMillis() - lastActivityMs.get() >= IDLE_TIMEOUT_MS) {
                        finished.set(true)
                        runCatching { socket.close() }
                        break
                    }
                }
            }
            try {
                while (isActive && !socket.isClosed && !finished.get()) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    lastActivityMs.set(System.currentTimeMillis())
                    // Atender cada socket em paralelo evita que sockets preconnect ociosos do telemóvel bloqueiem o pedido real
                    launch(Dispatchers.IO) {
                        val acceptedToken = handleClient(client, pin, copy) { validPin ->
                            lastActivityMs.set(System.currentTimeMillis())
                            if (!validPin && failedAttempts.incrementAndGet() >= MAX_FAILED_ATTEMPTS) {
                                finished.set(true)
                                runCatching { socket.close() }
                            }
                        }
                        if (acceptedToken) {
                            finished.set(true)
                            runCatching { socket.close() }
                        }
                    }
                }
            } finally {
                idleWatchdog.cancel()
                runCatching { socket.close() }
                if (sessionCounter.get() == sessionId) {
                    if (serverSocket === socket) {
                        serverSocket = null
                    }
                    acceptJob = null
                    onBridgeStopped()
                }
            }
        }

        return StartInfo(
            port = port,
            pinCode = pin,
            accessUrls = urls,
        )
    }

    fun stop() {
        sessionCounter.incrementAndGet()
        val sock = serverSocket
        serverSocket = null
        val job = acceptJob
        acceptJob = null
        runCatching { sock?.close() }
        job?.cancel()
    }

    private suspend fun handleClient(
        socket: Socket,
        expectedPin: String,
        copy: BridgeUiCopy,
        onPinEvaluated: (Boolean) -> Unit,
    ): Boolean {
        return runCatching {
            socket.soTimeout = SOCKET_TIMEOUT_MS
            val input = BufferedInputStream(socket.getInputStream())
            val request = readHttpRequest(input, socket) ?: return false

            if (request.method == "GET" && request.path == "/favicon.ico") {
                writeEmptyResponse(socket, 204, "No Content")
                return false
            }

            if ((request.method == "GET" || request.method == "HEAD") && request.path == "/") {
                writeHtmlResponse(
                    socket = socket,
                    statusCode = 200,
                    html = buildFormHtml(copy, statusMessage = null),
                    headOnly = request.method == "HEAD",
                )
                return false
            }

            if (request.method == "POST" && request.path == "/submit") {
                val params = runCatching {
                    parseFormBody(String(request.body, Charsets.UTF_8))
                }.getOrElse {
                    writeEmptyResponse(socket, 400, "Bad Request")
                    return false
                }
                val pin = params["pin"].orEmpty().filter { it.isDigit() }
                val token = GitHubTokenVault.sanitizeToken(params["token"])

                val pinValid = MessageDigest.isEqual(
                    pin.toByteArray(Charsets.UTF_8),
                    expectedPin.toByteArray(Charsets.UTF_8),
                )
                onPinEvaluated(pinValid)
                if (!pinValid) {
                    writeHtmlResponse(socket, 403, buildFormHtml(copy, statusMessage = copy.invalidPinMessage))
                    return false
                }
                if (token.isEmpty()) {
                    writeHtmlResponse(socket, 400, buildFormHtml(copy, statusMessage = copy.emptyTokenMessage))
                    return false
                }

                val submitResult = onTokenReceived(token)
                if (!submitResult.accepted) {
                    val reasonText = submitResult.detail.orEmpty().ifBlank { "?" }
                    val formattedError = runCatching {
                        String.format(Locale.getDefault(), copy.saveFailedMessageFormat, reasonText)
                    }.getOrDefault(reasonText)
                    writeHtmlResponse(socket, 400, buildFormHtml(copy, statusMessage = formattedError))
                    return false
                }

                writeHtmlResponse(socket, 200, buildSuccessHtml(copy, submitResult.detail))
                return true
            }

            writeHtmlResponse(socket, 200, buildFormHtml(copy, statusMessage = null))
            false
        }.getOrDefault(false).also {
            runCatching { socket.close() }
        }
    }

    private data class ParsedHttpRequest(
        val method: String,
        val path: String,
        val body: ByteArray,
    )

    private fun readHttpRequest(input: BufferedInputStream, socket: Socket): ParsedHttpRequest? {
        val headerBuf = ByteArrayOutputStream()
        val buf = ByteArray(2048)
        var headerEndIdx = -1

        while (headerBuf.size() < MAX_HEADER_BYTES) {
            val count = input.read(buf)
            if (count <= 0) break
            headerBuf.write(buf, 0, count)
            val currentBytes = headerBuf.toByteArray()
            headerEndIdx = findHeaderEnd(currentBytes)
            if (headerEndIdx >= 0) break
        }

        val allInitial = headerBuf.toByteArray()
        if (headerEndIdx < 0) return null

        val headerBytes = allInitial.copyOfRange(0, headerEndIdx)
        val headerText = String(headerBytes, Charsets.ISO_8859_1)
        val lines = headerText.split("\r\n")
        val parts = lines.firstOrNull().orEmpty().split(' ')
        val method = parts.getOrNull(0)?.uppercase(Locale.ROOT).orEmpty()
        val path = parts.getOrNull(1).orEmpty().substringBefore('?')

        var contentLength = 0
        var expectsContinue = false
        for (line in lines.drop(1)) {
            val lower = line.lowercase(Locale.ROOT)
            if (lower.startsWith("content-length:")) {
                contentLength = line.substringAfter(':').trim().toIntOrNull()?.coerceIn(0, MAX_BODY_BYTES) ?: 0
            } else if (lower.startsWith("expect:") && "100-continue" in lower) {
                expectsContinue = true
            }
        }

        if (expectsContinue) {
            runCatching {
                val out = socket.getOutputStream()
                out.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray(Charsets.ISO_8859_1))
                out.flush()
            }
        }

        val bodyStart = headerEndIdx + 4
        val bodyOut = ByteArrayOutputStream()
        if (allInitial.size > bodyStart) {
            val initialBodyLen = minOf(allInitial.size - bodyStart, contentLength)
            bodyOut.write(allInitial, bodyStart, initialBodyLen)
        }

        while (bodyOut.size() < contentLength) {
            val remaining = contentLength - bodyOut.size()
            val count = input.read(buf, 0, minOf(buf.size, remaining))
            if (count <= 0) break
            bodyOut.write(buf, 0, count)
        }

        return ParsedHttpRequest(
            method = method,
            path = path,
            body = bodyOut.toByteArray(),
        )
    }

    private fun findHeaderEnd(bytes: ByteArray): Int {
        for (i in 0..(bytes.size - 4)) {
            if (bytes[i] == '\r'.code.toByte() &&
                bytes[i + 1] == '\n'.code.toByte() &&
                bytes[i + 2] == '\r'.code.toByte() &&
                bytes[i + 3] == '\n'.code.toByte()
            ) {
                return i
            }
        }
        return -1
    }

    private fun writeEmptyResponse(socket: Socket, statusCode: Int, reason: String) {
        val headers = "HTTP/1.1 $statusCode $reason\r\nConnection: close\r\nContent-Length: 0\r\n\r\n"
        val stream = socket.getOutputStream()
        stream.write(headers.toByteArray(Charsets.ISO_8859_1))
        stream.flush()
    }

    private fun writeHtmlResponse(
        socket: Socket,
        statusCode: Int,
        html: String,
        headOnly: Boolean = false,
    ) {
        val bodyBytes = html.toByteArray(Charsets.UTF_8)
        val reason = when (statusCode) {
            200 -> "OK"
            400 -> "Bad Request"
            403 -> "Forbidden"
            else -> "Not Found"
        }
        val headers = buildString {
            append("HTTP/1.1 $statusCode $reason\r\n")
            append("Content-Type: text/html; charset=utf-8\r\n")
            append("Cache-Control: no-store\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        val stream = socket.getOutputStream()
        stream.write(headers.toByteArray(Charsets.ISO_8859_1))
        if (!headOnly) {
            stream.write(bodyBytes)
        }
        stream.flush()
    }

    private fun buildFormHtml(copy: BridgeUiCopy, statusMessage: String?): String {
        val escapedNotice = statusMessage?.let {
            """<p class="notice">${escapeHtml(it)}</p>"""
        }.orEmpty()
        return """
            <!doctype html>
            <html>
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1" />
              <title>${escapeHtml(copy.pageTitle)}</title>
              <style>
                body{font-family:sans-serif;background:#090C11;color:#F4F7FB;padding:24px;max-width:460px;margin:auto}
                label{display:block;margin-top:16px;font-size:14px;color:#A5B1C2}
                input{width:100%;box-sizing:border-box;margin-top:6px;padding:12px;border-radius:8px;border:1px solid #30394D;background:#121722;color:#F4F7FB;font-size:16px}
                button{margin-top:20px;width:100%;padding:14px;border-radius:10px;border:none;background:#7DB5FF;color:#071326;font-weight:700;font-size:16px}
                .notice{margin-top:12px;padding:12px;border-radius:8px;background:#5C1A20;color:#FFDAD6;font-weight:600}
              </style>
            </head>
            <body>
              <h2>${escapeHtml(copy.pageTitle)}</h2>
              <p>${escapeHtml(copy.pageSubtitle)}</p>
              $escapedNotice
              <form method="post" action="/submit" accept-charset="UTF-8">
                <label>${escapeHtml(copy.pinLabel)}</label>
                <input name="pin" type="text" inputmode="numeric" maxlength="10" autocomplete="off" autocapitalize="off" spellcheck="false" required />
                <label>${escapeHtml(copy.tokenLabel)}</label>
                <input name="token" type="password" autocomplete="off" autocapitalize="off" spellcheck="false" required />
                <button type="submit">${escapeHtml(copy.submitLabel)}</button>
              </form>
            </body>
            </html>
        """.trimIndent()
    }

    private fun buildSuccessHtml(copy: BridgeUiCopy, extraDetail: String?): String {
        val detailHtml = extraDetail?.takeIf { it.isNotBlank() }?.let {
            """<p class="detail">${escapeHtml(it)}</p>"""
        }.orEmpty()
        return """
            <!doctype html>
            <html>
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1" />
              <title>${escapeHtml(copy.pageTitle)}</title>
              <style>
                body{font-family:sans-serif;background:#090C11;color:#F4F7FB;padding:24px;max-width:460px;margin:auto}
                h2{color:#5AD69D}
                .detail{color:#A5B1C2;font-size:14px}
              </style>
            </head>
            <body>
              <h2>${escapeHtml(copy.pageTitle)}</h2>
              <p>${escapeHtml(copy.successMessage)}</p>
              $detailHtml
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    companion object {
        private const val SOCKET_TIMEOUT_MS = 15_000
        private const val MAX_HEADER_BYTES = 16 * 1024
        private const val MAX_BODY_BYTES = 16 * 1024
        private const val MAX_FAILED_ATTEMPTS = 5

        fun parseFormBody(body: String): Map<String, String> {
            if (body.isBlank()) return emptyMap()
            val result = LinkedHashMap<String, String>()
            for (pair in body.split('&')) {
                if (pair.isEmpty()) continue
                val eq = pair.indexOf('=')
                val rawKey = if (eq >= 0) pair.substring(0, eq) else pair
                val rawVal = if (eq >= 0) pair.substring(eq + 1) else ""
                val key = URLDecoder.decode(rawKey, "UTF-8")
                val value = URLDecoder.decode(rawVal, "UTF-8")
                result[key] = value
            }
            return result
        }

        private const val IDLE_TIMEOUT_MS = 5 * 60 * 1000L
        private const val IDLE_CHECK_INTERVAL_MS = 10_000L

        fun findLanIpv4Addresses(): List<String> {
            return runCatching {
                NetworkInterface.getNetworkInterfaces()
                    ?.toList()
                    .orEmpty()
                    .filter { iface -> iface.isUp && !iface.isLoopback && !iface.isPointToPoint }
                    .flatMap { iface -> iface.inetAddresses.toList() }
                    .filterIsInstance<Inet4Address>()
                    .map { it.hostAddress.orEmpty() }
                    .filter { ip ->
                        ip.isNotEmpty() &&
                            !ip.startsWith("127.") &&
                            !ip.startsWith("169.254.") &&
                            !ip.startsWith("10.215.173.")
                    }
                    .distinct()
            }.getOrDefault(emptyList())
        }
    }
}
