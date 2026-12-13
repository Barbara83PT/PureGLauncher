package io.pureg.launcher.core.network

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection

/**
 * Leitura limitada de corpos HTTP (proteção contra respostas enormes ou maliciosas).
 *
 * Lê no máximo [maxBytes] do stream. Quando o corpo excede o teto, devolve o prefixo
 * lido até ao teto — os parsers JSON a jusante falham então de forma controlada
 * (`runCatching` → estado vazio/erro tipado), em vez de carregar gigabytes para memória
 * numa box de ≤ 2 GB de RAM.
 *
 * Para `errorStream` (corpo de erro) também é segura: nunca bloqueia nem lança por
 * excesso de tamanho.
 *
 * @param charset nome do charset para decodificar (por omissão UTF-8).
 */
object BoundedHttpReader {

    /** Teto generoso para JSON de bibliotecas (Simkl/TMDB): 4 MB. */
    const val MAX_JSON_BYTES: Int = 4 * 1024 * 1024

    /** Teto para feeds de texto pequenos (mensagem pessoal): 512 KB. */
    const val MAX_FEED_BYTES: Int = 512 * 1024

    private const val BUFFER_BYTES = 8192

    /**
     * Lê [connection]'s `inputStream` (ou `errorStream` quando [errorBody] é true)
     * com teto de [maxBytes]. Devolve `null` quando o stream está ausente.
     */
    fun readBoundedUtf8(connection: HttpURLConnection, maxBytes: Int, errorBody: Boolean = false): String? {
        val stream: InputStream? = if (errorBody) {
            connection.errorStream
        } else {
            runCatching { connection.inputStream }.getOrNull()
        }
        if (stream == null) return null
        return readBoundedUtf8(stream, maxBytes)
    }

    /** Lê [input] com teto de [maxBytes] e decodifica em UTF-8. Não fecha o stream. */
    fun readBoundedUtf8(input: InputStream, maxBytes: Int): String {
        require(maxBytes > 0) { "maxBytes deve ser positivo" }
        val out = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
        val buffer = ByteArray(BUFFER_BYTES)
        var remaining = maxBytes
        while (remaining > 0) {
            val toRead = minOf(buffer.size, remaining)
            val read = input.read(buffer, 0, toRead)
            if (read <= 0) break
            out.write(buffer, 0, read)
            remaining -= read
        }
        return out.toString(Charsets.UTF_8.name())
    }

    /** Verdadeiro quando o conteúdo declarado excede o teto (heurística pré-leitura). */
    fun exceedsTetos(bytes: Long, maxBytes: Int): Boolean = bytes > maxBytes
}
