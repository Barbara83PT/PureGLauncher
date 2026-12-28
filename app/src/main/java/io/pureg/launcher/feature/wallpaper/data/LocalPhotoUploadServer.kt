package io.pureg.launcher.feature.wallpaper.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Estado ao vivo do servidor HTTP local temporário para envio de fotos pelo telemóvel.
 */
sealed interface UploadServerState {
    data object Idle : UploadServerState
    data object Starting : UploadServerState
    data class Waiting(val url: String) : UploadServerState
    data class Receiving(val url: String) : UploadServerState
    data class Applied(val updatedAtMillis: Long) : UploadServerState
    data object TimedOut : UploadServerState
    data class Error(val reason: ServerError) : UploadServerState

    enum class ServerError {
        NO_NETWORK,
        BIND_FAILED,
    }
}

/**
 * Servidor HTTP mínimo em rede local (`java.net.ServerSocket` + Coroutines em [Dispatchers.IO])
 * para receber uma foto do telemóvel via QR Code, sem Ktor nem Netty:
 * - Deteta o IPv4 privado ativo da box TV;
 * - Abre porta 8765 (com fallback para porta efémera `0`) apenas durante a sessão;
 * - Protege `GET /` e `POST /upload` com token aleatório curto por sessão (`?t=<TOKEN>`);
 * - Valida `Content-Length <= 20 MB`, processa com [CustomPhotoProcessor], guarda preferências,
 *   devolve `{ "ok": true }` e encerra automaticamente;
 * - Timeout automático de 5 minutos e encerramento seguro via [stop].
 */
class LocalPhotoUploadServer internal constructor(
    private val appContext: Context?,
    private val onPhotoProcessed: suspend (CustomPhotoProcessor.ProcessResult.Success) -> Unit,
    private val localIpProvider: () -> String? = ::findLocalPrivateIpv4,
    private val preferredPort: Int = PREFERRED_PORT,
    private val bindAddress: InetAddress? = null,
    private val headerTimeoutMs: Int = CLIENT_HEADER_TIMEOUT_MS,
    private val bodyTimeoutMs: Int = CLIENT_BODY_TIMEOUT_MS,
    private val maxConcurrentClients: Int = MAX_CONCURRENT_CLIENTS,
    private val photoStreamProcessor: (suspend (InputStream) -> CustomPhotoProcessor.ProcessResult)? = null,
) {
    constructor(
        context: Context,
        onPhotoProcessed: suspend (CustomPhotoProcessor.ProcessResult.Success) -> Unit,
    ) : this(
        appContext = context.applicationContext,
        onPhotoProcessed = onPhotoProcessed,
    )

    private val _state = MutableStateFlow<UploadServerState>(UploadServerState.Idle)
    val state: StateFlow<UploadServerState> = _state.asStateFlow()

    private val lock = Any()
    private var serverScope: CoroutineScope? = null
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var timeoutJob: Job? = null

    fun start() {
        stop()
        _state.value = UploadServerState.Starting
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        synchronized(lock) {
            serverScope = scope
        }

        acceptJob = scope.launch {
            val localIp = localIpProvider()
            if (localIp == null) {
                _state.value = UploadServerState.Error(UploadServerState.ServerError.NO_NETWORK)
                return@launch
            }

            val socket = openServerSocket()
            if (socket == null) {
                _state.value = UploadServerState.Error(UploadServerState.ServerError.BIND_FAILED)
                return@launch
            }

            val token = generateSessionToken()
            val url = "http://$localIp:${socket.localPort}/?t=$token"
            val clientSemaphore = Semaphore(maxConcurrentClients.coerceAtLeast(1))
            val uploadCompleted = AtomicBoolean(false)
            synchronized(lock) {
                serverSocket = socket
            }
            _state.value = UploadServerState.Waiting(url)

            timeoutJob = scope.launch {
                delay(SESSION_TIMEOUT_MILLIS)
                val current = _state.value
                if (current is UploadServerState.Waiting || current is UploadServerState.Receiving) {
                    _state.value = UploadServerState.TimedOut
                    closeSocketQuietly()
                }
            }

            try {
                while (isActive && !socket.isClosed && !uploadCompleted.get()) {
                    val client = try {
                        socket.accept()
                    } catch (_: SocketTimeoutException) {
                        continue
                    } catch (_: IOException) {
                        break
                    }

                    scope.launch {
                        if (uploadCompleted.get()) {
                            runCatching { client.close() }
                            return@launch
                        }
                        clientSemaphore.withPermit {
                            if (uploadCompleted.get()) {
                                runCatching { client.close() }
                                return@withPermit
                            }
                            val completed = handleClient(
                                client = client,
                                expectedToken = token,
                                sessionUrl = url,
                            )
                            if (completed && uploadCompleted.compareAndSet(false, true)) {
                                timeoutJob?.cancel()
                                closeSocketQuietly()
                            }
                        }
                    }
                }
            } finally {
                closeSocketQuietly()
                timeoutJob?.cancel()
            }
        }
    }

    fun stop() {
        val scopeToCancel: CoroutineScope?
        synchronized(lock) {
            timeoutJob?.cancel()
            timeoutJob = null
            acceptJob?.cancel()
            acceptJob = null
            runCatching { serverSocket?.close() }
            serverSocket = null
            scopeToCancel = serverScope
            serverScope = null
        }
        scopeToCancel?.cancel()
        if (_state.value !is UploadServerState.Applied) {
            _state.value = UploadServerState.Idle
        }
    }

    private fun closeSocketQuietly() {
        synchronized(lock) {
            runCatching { serverSocket?.close() }
            serverSocket = null
        }
    }

    private fun openServerSocket(): ServerSocket? {
        val preferred = runCatching {
            ServerSocket().apply {
                reuseAddress = true
                bind(
                    if (bindAddress != null) {
                        java.net.InetSocketAddress(bindAddress, preferredPort)
                    } else {
                        java.net.InetSocketAddress(preferredPort)
                    },
                )
                soTimeout = ACCEPT_POLL_MS
            }
        }.getOrNull()
        if (preferred != null) return preferred

        return runCatching {
            ServerSocket().apply {
                reuseAddress = true
                bind(
                    if (bindAddress != null) {
                        java.net.InetSocketAddress(bindAddress, 0)
                    } else {
                        java.net.InetSocketAddress(0)
                    },
                )
                soTimeout = ACCEPT_POLL_MS
            }
        }.getOrNull()
    }

    /**
     * Trata um pedido HTTP completo. Devolve `true` quando a fotografia foi aplicada com sucesso
     * e o servidor deve encerrar.
     */
    private suspend fun handleClient(
        client: Socket,
        expectedToken: String,
        sessionUrl: String,
    ): Boolean {
        return client.use { sock ->
            runCatching {
                // Timeout curto para leitura dos cabeçalhos HTTP (evita que sockets preconnect
                // ociosos do browser bloqueiem o servidor); o corpo de upload eleva para bodyTimeoutMs.
                sock.soTimeout = headerTimeoutMs
                val input = BufferedInputStream(sock.getInputStream(), 16 * 1024)
                val output = sock.getOutputStream()

                val request = try {
                    readHttpRequestHead(input)
                } catch (_: SocketTimeoutException) {
                    return@runCatching false
                }
                if (request == null) {
                    writeResponse(output, 400, "Bad Request", MIME_JSON, """{"ok":false,"error":"bad_request"}""")
                    return@runCatching false
                }

                val token = request.queryParams["t"].orEmpty()
                if (!isTokenValid(expectedToken, token)) {
                    writeResponse(output, 403, "Forbidden", MIME_JSON, """{"ok":false,"error":"forbidden"}""")
                    return@runCatching false
                }

                when {
                    request.method == "GET" && (request.path == "/" || request.path.isEmpty()) -> {
                        val html = buildUploadPageHtml(expectedToken)
                        writeResponse(output, 200, "OK", MIME_HTML, html)
                        false
                    }

                    request.method == "POST" && request.path == "/upload" -> {
                        sock.soTimeout = bodyTimeoutMs
                        handlePhotoUpload(
                            request = request,
                            input = input,
                            output = output,
                            sessionUrl = sessionUrl,
                        )
                    }

                    else -> {
                        writeResponse(output, 404, "Not Found", MIME_JSON, """{"ok":false,"error":"not_found"}""")
                        false
                    }
                }
            }.getOrDefault(false)
        }
    }

    private suspend fun handlePhotoUpload(
        request: HttpRequestHead,
        input: InputStream,
        output: OutputStream,
        sessionUrl: String,
    ): Boolean {
        val contentLengthRaw = request.headers["content-length"]
        val contentLength = contentLengthRaw?.toLongOrNull()
        if (contentLength == null || contentLength <= 0L) {
            writeResponse(output, 400, "Bad Request", MIME_JSON, """{"ok":false,"error":"invalid_content_length"}""")
            return false
        }
        if (contentLength > CustomPhotoProcessor.MAX_FILE_SIZE_BYTES) {
            writeResponse(output, 413, "Payload Too Large", MIME_JSON, """{"ok":false,"error":"file_too_large"}""")
            return false
        }

        _state.value = UploadServerState.Receiving(sessionUrl)
        val boundedStream = BoundedInputStream(input, contentLength)
        val result = if (photoStreamProcessor != null) {
            photoStreamProcessor.invoke(boundedStream)
        } else {
            val ctx = appContext ?: return false
            CustomPhotoProcessor.processFromStream(ctx, boundedStream)
        }
        return when (result) {
            is CustomPhotoProcessor.ProcessResult.Success -> {
                onPhotoProcessed(result)
                writeResponse(output, 200, "OK", MIME_JSON, """{"ok":true}""")
                _state.value = UploadServerState.Applied(result.updatedAtMillis)
                true
            }

            is CustomPhotoProcessor.ProcessResult.Failure -> {
                _state.value = UploadServerState.Waiting(sessionUrl)
                when (result.reason) {
                    CustomPhotoProcessor.ErrorReason.FILE_TOO_LARGE -> {
                        writeResponse(
                            output,
                            413,
                            "Payload Too Large",
                            MIME_JSON,
                            """{"ok":false,"error":"file_too_large"}""",
                        )
                    }

                    CustomPhotoProcessor.ErrorReason.UNSUPPORTED_FORMAT -> {
                        writeResponse(
                            output,
                            415,
                            "Unsupported Media Type",
                            MIME_JSON,
                            """{"ok":false,"error":"unsupported_format"}""",
                        )
                    }

                    CustomPhotoProcessor.ErrorReason.DECODE_FAILED,
                    CustomPhotoProcessor.ErrorReason.IO_ERROR,
                    -> {
                        writeResponse(
                            output,
                            422,
                            "Unprocessable Entity",
                            MIME_JSON,
                            """{"ok":false,"error":"processing_failed"}""",
                        )
                    }
                }
                false
            }
        }
    }

    private data class HttpRequestHead(
        val method: String,
        val path: String,
        val queryParams: Map<String, String>,
        val headers: Map<String, String>,
    )

    private fun readHttpRequestHead(input: InputStream): HttpRequestHead? {
        val headerBytes = ByteArrayOutputStream(512)
        var matched = 0
        var total = 0
        while (total < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b == -1) return null
            headerBytes.write(b)
            total++
            matched = when {
                matched == 0 && b == '\r'.code -> 1
                matched == 1 && b == '\n'.code -> 2
                matched == 2 && b == '\r'.code -> 3
                matched == 3 && b == '\n'.code -> 4
                b == '\r'.code -> 1
                else -> 0
            }
            if (matched == 4) break
        }
        if (matched != 4) return null

        val raw = headerBytes.toString(StandardCharsets.ISO_8859_1.name())
        val lines = raw.split("\r\n")
        val requestLine = lines.firstOrNull()?.trim().orEmpty()
        val parts = requestLine.split(' ')
        if (parts.size < 2) return null

        val method = parts[0].uppercase(Locale.US)
        val rawTarget = parts[1]
        val queryIdx = rawTarget.indexOf('?')
        val path = if (queryIdx >= 0) rawTarget.substring(0, queryIdx) else rawTarget
        val query = if (queryIdx >= 0) rawTarget.substring(queryIdx + 1) else ""
        val queryParams = parseQueryParams(query)

        val headers = HashMap<String, String>(16)
        for (i in 1 until lines.size) {
            val line = lines[i]
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon > 0) {
                val key = line.substring(0, colon).trim().lowercase(Locale.US)
                val value = line.substring(colon + 1).trim()
                headers[key] = value
            }
        }
        return HttpRequestHead(method = method, path = path, queryParams = queryParams, headers = headers)
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val out = HashMap<String, String>(4)
        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val key = if (eq >= 0) pair.substring(0, eq) else pair
            val value = if (eq >= 0) pair.substring(eq + 1) else ""
            val decodedKey = runCatching { URLDecoder.decode(key, "UTF-8") }.getOrDefault(key)
            val decodedVal = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
            out[decodedKey] = decodedVal
        }
        return out
    }

    private fun writeResponse(
        output: OutputStream,
        statusCode: Int,
        reason: String,
        contentType: String,
        body: String,
    ) {
        val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 ").append(statusCode).append(' ').append(reason).append("\r\n")
            append("Content-Type: ").append(contentType).append("\r\n")
            append("Content-Length: ").append(bodyBytes.size).append("\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(StandardCharsets.ISO_8859_1))
        output.write(bodyBytes)
        output.flush()
    }

    private class BoundedInputStream(
        input: InputStream,
        private var remaining: Long,
    ) : FilterInputStream(input) {
        override fun read(): Int {
            if (remaining <= 0L) return -1
            val b = super.read()
            if (b != -1) remaining--
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (remaining <= 0L) return -1
            val toRead = minOf(len.toLong(), remaining).toInt()
            val count = super.read(b, off, toRead)
            if (count > 0) remaining -= count
            return count
        }
    }

    companion object {
        const val PREFERRED_PORT = 8765
        const val SESSION_TIMEOUT_MILLIS = 5L * 60L * 1000L
        internal const val MAX_CONCURRENT_CLIENTS = 4
        internal const val CLIENT_HEADER_TIMEOUT_MS = 5_000
        internal const val CLIENT_BODY_TIMEOUT_MS = 30_000
        private const val ACCEPT_POLL_MS = 1000
        private const val MAX_HEADER_BYTES = 8 * 1024
        private const val TOKEN_LENGTH = 10
        private const val TOKEN_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private const val MIME_HTML = "text/html; charset=utf-8"
        private const val MIME_JSON = "application/json; charset=utf-8"

        internal fun generateSessionToken(random: SecureRandom = SecureRandom()): String {
            val chars = CharArray(TOKEN_LENGTH)
            for (i in chars.indices) {
                chars[i] = TOKEN_ALPHABET[random.nextInt(TOKEN_ALPHABET.length)]
            }
            return String(chars)
        }

        internal fun isTokenValid(expected: String, provided: String): Boolean {
            if (expected.isEmpty() || provided.isEmpty()) return false
            return MessageDigest.isEqual(
                expected.toByteArray(StandardCharsets.UTF_8),
                provided.toByteArray(StandardCharsets.UTF_8),
            )
        }

        internal fun resolveUploadValidationError(
            expectedToken: String,
            providedToken: String,
            contentLength: Long?,
        ): Int? {
            if (!isTokenValid(expectedToken, providedToken)) return 403
            if (contentLength == null || contentLength <= 0L) return 400
            if (contentLength > CustomPhotoProcessor.MAX_FILE_SIZE_BYTES) return 413
            return null
        }

        internal fun mapProcessorFailureToHttpStatus(
            reason: CustomPhotoProcessor.ErrorReason,
        ): Int = when (reason) {
            CustomPhotoProcessor.ErrorReason.FILE_TOO_LARGE -> 413
            CustomPhotoProcessor.ErrorReason.UNSUPPORTED_FORMAT -> 415
            CustomPhotoProcessor.ErrorReason.DECODE_FAILED,
            CustomPhotoProcessor.ErrorReason.IO_ERROR,
            -> 422
        }

        /**
         * Verifica se [address] é um endereço IPv4 privado RFC 1918 (10.x, 172.16-31.x, 192.168.x)
         * ignorando loopback e link-local.
         */
        internal fun isPrivateIpv4(address: InetAddress): Boolean {
            if (address !is Inet4Address) return false
            if (address.isLoopbackAddress || address.isLinkLocalAddress || address.isAnyLocalAddress) {
                return false
            }
            val b = address.address
            if (b.size != 4) return false
            val b0 = b[0].toInt() and 0xFF
            val b1 = b[1].toInt() and 0xFF
            return b0 == 10 ||
                (b0 == 172 && b1 in 16..31) ||
                (b0 == 192 && b1 == 168)
        }

        /**
         * Deteta o IPv4 privado ativo da box TV, dando prioridade a interfaces Wi-Fi/Ethernet.
         */
        fun findLocalPrivateIpv4(): String? = runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
            var bestIp: String? = null
            var bestScore = Int.MIN_VALUE

            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val name = iface.name.orEmpty().lowercase(Locale.US)
                val score = when {
                    name.startsWith("wlan") || name.startsWith("eth") -> 100
                    name.startsWith("en") -> 80
                    name.startsWith("tun") || name.startsWith("ppp") || name.startsWith("rmnet") -> 10
                    else -> 50
                }
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (isPrivateIpv4(addr)) {
                        val host = addr.hostAddress
                        if (!host.isNullOrBlank() && score > bestScore) {
                            bestScore = score
                            bestIp = host
                        }
                    }
                }
            }
            bestIp
        }.getOrNull()

        internal fun buildUploadPageHtml(token: String): String = """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<title>PureG TV · Wallpaper</title>
<style>
  :root{color-scheme:dark}
  *{box-sizing:border-box}
  body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;padding:20px;background:#0a0f18;color:#eef3fb;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif}
  .card{width:100%;max-width:440px;background:#131b29;border:1px solid rgba(255,255,255,.1);border-radius:20px;padding:24px;box-shadow:0 18px 50px rgba(0,0,0,.45)}
  h1{margin:0 0 6px;font-size:21px;font-weight:700}
  p{margin:0 0 18px;font-size:14px;line-height:1.45;color:#9fb0c9}
  .picker{display:block;width:100%;padding:16px;text-align:center;border:1.5px dashed rgba(120,175,255,.45);border-radius:14px;background:rgba(77,163,255,.08);color:#dceaff;font-weight:600;cursor:pointer}
  input[type=file]{display:none}
  .preview-wrap{margin-top:16px;display:none;border-radius:14px;overflow:hidden;border:1px solid rgba(255,255,255,.12);background:#090d14}
  .preview-wrap img{display:block;width:100%;max-height:240px;object-fit:cover}
  .btn{margin-top:16px;width:100%;padding:14px 18px;border:0;border-radius:12px;background:#4da3ff;color:#081220;font-size:16px;font-weight:700;cursor:pointer}
  .btn:disabled{opacity:.45;cursor:not-allowed}
  .status{margin-top:14px;min-height:22px;font-size:14px;text-align:center;color:#b8c8df}
  .ok{color:#5ee39a;font-weight:600}
  .err{color:#ff7b7b;font-weight:600}
</style>
</head>
<body>
<main class="card">
  <h1>PureG TV Wallpaper</h1>
  <p>Select a JPEG, PNG or WebP photo (max. 20 MB) to apply it on your TV over local Wi-Fi.</p>
  <label class="picker" for="photoInput" id="pickerLabel">Choose photo</label>
  <input type="file" id="photoInput" accept="image/*">
  <div class="preview-wrap" id="previewWrap"><img id="previewImg" alt="Preview"></div>
  <button class="btn" id="sendBtn" disabled>Send to TV</button>
  <div class="status" id="statusText"></div>
</main>
<script>
  const token = "$token";
  const input = document.getElementById("photoInput");
  const previewWrap = document.getElementById("previewWrap");
  const previewImg = document.getElementById("previewImg");
  const sendBtn = document.getElementById("sendBtn");
  const statusText = document.getElementById("statusText");
  const pickerLabel = document.getElementById("pickerLabel");
  let selectedFile = null;
  let objectUrl = null;

  input.addEventListener("change", () => {
    const file = input.files && input.files[0];
    if (!file) return;
    selectedFile = file;
    if (objectUrl) URL.revokeObjectURL(objectUrl);
    objectUrl = URL.createObjectURL(file);
    previewImg.src = objectUrl;
    previewWrap.style.display = "block";
    pickerLabel.textContent = file.name;
    statusText.className = "status";
    if (file.size > 20 * 1024 * 1024) {
      statusText.className = "status err";
      statusText.textContent = "File exceeds the 20 MB limit.";
      sendBtn.disabled = true;
    } else {
      statusText.textContent = "";
      sendBtn.disabled = false;
    }
  });

  sendBtn.addEventListener("click", async () => {
    if (!selectedFile) return;
    sendBtn.disabled = true;
    statusText.className = "status";
    statusText.textContent = "Sending photo to TV...";
    try {
      const res = await fetch("/upload?t=" + encodeURIComponent(token), {
        method: "POST",
        headers: { "Content-Type": selectedFile.type || "application/octet-stream" },
        body: selectedFile
      });
      if (res.ok) {
        statusText.className = "status ok";
        statusText.textContent = "Applied on TV! You can close this page.";
        return;
      }
      statusText.className = "status err";
      if (res.status === 413) statusText.textContent = "Photo is too large (max. 20 MB).";
      else if (res.status === 415) statusText.textContent = "Unsupported image format (use JPEG, PNG or WebP).";
      else if (res.status === 403) statusText.textContent = "Session expired. Scan the QR code again.";
      else statusText.textContent = "Upload failed (HTTP " + res.status + ").";
      sendBtn.disabled = false;
    } catch (e) {
      statusText.className = "status err";
      statusText.textContent = "Connection error. Check that phone and TV are on the same Wi-Fi.";
      sendBtn.disabled = false;
    }
  });
</script>
</body>
</html>
        """.trimIndent()
    }
}
