package io.pureg.launcher.feature.updater

import org.json.JSONObject
import java.io.File

/**
 * Estado persistido de uma verificação automática concluída: `ETag` da resposta e
 * corpo JSON da release, para suportar `If-None-Match` (HTTP 304) no ciclo automático.
 * Vive em `cacheDir/updates/` — o `cleanupStaleCache()` só apaga `.apk`/`.part`,
 * portanto o estado sobrevive às limpezas de APK. Nunca lança.
 */
data class UpdateCheckState(
    val etag: String? = null,
    val savedAtMillis: Long = 0L,
    val rawJson: String = "",
)

object UpdateCheckStateStore {

    /** Limite do corpo cacheado (defesa contra respostas gigantes/notas enormes). */
    const val MAX_BODY_BYTES: Int = 128_000

    private const val FILE_NAME = "last-check-state.json"

    fun stateFile(updatesDir: File): File = File(updatesDir, FILE_NAME)

    /**
     * Serialização pura (testável em JVM): `{ "etag": ..., "savedAtMillis": ..., "body": ... }`.
     * Corpo vazio ou acima de [MAX_BODY_BYTES] é rejeitado (devolve `null`).
     */
    fun parseState(raw: String?): UpdateCheckState? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val body = obj.optString("body")
            if (body.isBlank()) return@runCatching null
            if (body.toByteArray(Charsets.UTF_8).size > MAX_BODY_BYTES) return@runCatching null
            val etag = obj.optString("etag").trim().ifEmpty { null }
            UpdateCheckState(
                etag = etag,
                savedAtMillis = obj.optLong("savedAtMillis", 0L),
                rawJson = body,
            )
        }.getOrNull()
    }

    /** Serialização pura (testável em JVM); devolve `""` em caso de falha. */
    fun serializeState(state: UpdateCheckState): String = runCatching {
        if (state.rawJson.isBlank() || state.rawJson.toByteArray(Charsets.UTF_8).size > MAX_BODY_BYTES) {
            return@runCatching ""
        }
        JSONObject()
            .put("etag", state.etag.orEmpty())
            .put("savedAtMillis", state.savedAtMillis)
            .put("body", state.rawJson)
            .toString()
    }.getOrDefault("")

    /** Carga atómica do ficheiro de estado; `null` quando ausente, corrompido ou gigante. */
    fun load(updatesDir: File): UpdateCheckState? {
        val file = stateFile(updatesDir)
        if (!file.isFile) return null
        return runCatching {
            if (file.length() > MAX_BODY_BYTES + 4_096L) return@runCatching null
            parseState(file.readText())
        }.getOrNull()
    }

    /** Gravação atómica (`.tmp` → rename); devolve `false` quando nada foi gravado. */
    fun save(updatesDir: File, state: UpdateCheckState): Boolean = runCatching {
        val serialized = serializeState(state)
        if (serialized.isEmpty()) return@runCatching false
        updatesDir.mkdirs()
        val tmp = File(updatesDir, "$FILE_NAME.tmp")
        tmp.writeText(serialized)
        val target = stateFile(updatesDir)
        if (target.exists()) target.delete()
        if (tmp.renameTo(target)) true else {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
            true
        }
    }.getOrDefault(false)

    /** Limpa o estado (ficheiro + temporário); silencioso. */
    fun clear(updatesDir: File) {
        runCatching {
            stateFile(updatesDir).delete()
            File(updatesDir, "$FILE_NAME.tmp").delete()
        }
    }
}
