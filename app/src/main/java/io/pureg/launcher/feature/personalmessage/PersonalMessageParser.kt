package io.pureg.launcher.feature.personalmessage

import java.net.URI
import java.security.MessageDigest
import java.time.LocalDate
import java.util.Locale

/**
 * Analisador puro e determinístico para o ficheiro `.txt` do cartão de mensagem diária / surpresa
 * e normalização segura de URLs HTTPS (incluindo GitHub Gist raw sem hash de commit).
 */
object PersonalMessageParser {

    private const val GIST_RAW_HOST = "gist.githubusercontent.com"
    private const val DEFAULT_FALLBACK_PROMPT = "Mensagem do dia"

    private val AVISO_LINE_REGEX = Regex("^AVISO\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE)
    private val SURPRESA_LINE_REGEX = Regex("^SURPRESA\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE)
    private val DATA_LINE_REGEX =
        Regex("^DATA\\s+(\\d{1,2})\\s*[-/]\\s*(\\d{1,2})\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE)
    private val HEX_COMMIT_REGEX = Regex("^[0-9a-fA-F]{7,64}$")

    /**
     * Valida que o URL usa exclusivamente `https://` e normaliza URLs do GitHub Gist:
     * `gist.githubusercontent.com/<user>/<id>/raw/<commit_hash>/<file>` -> `.../raw/<file>`.
     */
    fun normalizeFeedUrl(rawUrl: String): String? {
        val cleaned = rawUrl
            .replace("\uFEFF", "")
            .trim()
        if (cleaned.isEmpty() || cleaned.any { it.isWhitespace() || it.isISOControl() }) {
            return null
        }
        if (!cleaned.startsWith("https://", ignoreCase = true)) {
            return null
        }

        val parsedUri = runCatching { URI(cleaned) }.getOrNull() ?: return null
        if (!parsedUri.scheme.equals("https", ignoreCase = true)) {
            return null
        }
        if (!parsedUri.rawUserInfo.isNullOrEmpty()) {
            return null
        }
        val host = parsedUri.host?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (host.isEmpty()) {
            return null
        }

        val normalizedPath = normalizePathForHost(host = host, rawPath = parsedUri.rawPath.orEmpty())
        if (normalizedPath.isEmpty() || normalizedPath == "/") {
            return null
        }

        val portSuffix = if (parsedUri.port != -1 && parsedUri.port != 443) {
            ":${parsedUri.port}"
        } else {
            ""
        }
        val querySuffix = parsedUri.rawQuery?.takeIf { it.isNotEmpty() }?.let { "?$it" }.orEmpty()
        return "https://$host$portSuffix$normalizedPath$querySuffix"
    }

    private fun normalizePathForHost(host: String, rawPath: String): String {
        val segments = rawPath.split('/').filter { it.isNotEmpty() }
        if (host != GIST_RAW_HOST) {
            return if (rawPath.isEmpty()) "" else rawPath
        }

        if (segments.size >= 5 && segments[2].equals("raw", ignoreCase = true)) {
            val fileRemainder = segments.drop(4).joinToString("/")
            return "/${segments[0]}/${segments[1]}/raw/$fileRemainder"
        }

        if (segments.size == 4 &&
            segments[2].equals("raw", ignoreCase = true) &&
            HEX_COMMIT_REGEX.matches(segments[3])
        ) {
            return "/${segments[0]}/${segments[1]}/raw"
        }

        return if (segments.isEmpty()) "" else "/${segments.joinToString("/")}"
    }

    /**
     * Faz parsing tolerante do conteúdo `.txt` recebido (suporta `\r\n`, BOM UTF-8, comentários
     * `#` / `---`, espaços irregulares em edição no telemóvel e linhas vazias).
     */
    fun parseFeed(rawContent: String): ParsedPersonalMessageFeed {
        if (rawContent.isBlank()) {
            return ParsedPersonalMessageFeed()
        }

        val sanitized = rawContent.removePrefix("\uFEFF")
        val prompts = mutableListOf<String>()
        var surpriseRaw: String? = null
        val specialDates = mutableListOf<PersonalMessageDateEntry>()
        val dailyMessages = mutableListOf<String>()

        sanitized.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty() ||
                trimmed.startsWith("#") ||
                trimmed.startsWith("---")
            ) {
                return@forEach
            }

            AVISO_LINE_REGEX.matchEntire(trimmed)?.let { match ->
                val text = match.groupValues[1].trim()
                if (text.isNotEmpty()) {
                    prompts += text
                }
                return@forEach
            }

            SURPRESA_LINE_REGEX.matchEntire(trimmed)?.let { match ->
                val text = match.groupValues[1].trim()
                if (text.isNotEmpty() && surpriseRaw == null) {
                    surpriseRaw = text
                }
                return@forEach
            }

            DATA_LINE_REGEX.matchEntire(trimmed)?.let { match ->
                val day = match.groupValues[1].toIntOrNull()
                val month = match.groupValues[2].toIntOrNull()
                val text = match.groupValues[3].trim()
                if (day != null && month != null &&
                    day in 1..31 && month in 1..12 &&
                    text.isNotEmpty()
                ) {
                    specialDates += PersonalMessageDateEntry(
                        day = day,
                        month = month,
                        rawText = text,
                    )
                }
                return@forEach
            }

            dailyMessages += trimmed
        }

        return ParsedPersonalMessageFeed(
            prompts = prompts,
            surpriseRaw = surpriseRaw,
            specialDateEntries = specialDates,
            dailyMessages = dailyMessages,
        )
    }

    /**
     * Calcula o índice diário dos `AVISO:` com deslocação de ciclo para impedir que fiquem
     * emparelhados com as mesmas mensagens quando o número de mensagens for múltiplo dos avisos.
     */
    fun resolvePromptIndex(dayOfYear: Int, promptsCount: Int): Int {
        require(promptsCount > 0) { "promptsCount must be positive" }
        val cycleOffset = Math.floorDiv(dayOfYear, promptsCount)
        return Math.floorMod(dayOfYear + cycleOffset, promptsCount)
    }

    fun resolveForDate(
        feed: ParsedPersonalMessageFeed,
        date: LocalDate = LocalDate.now(),
        fallbackPrompt: String = DEFAULT_FALLBACK_PROMPT,
    ): ResolvedPersonalMessage? {
        val dayOfYear = date.dayOfYear
        val resolvedFallback = fallbackPrompt.trim().ifEmpty { DEFAULT_FALLBACK_PROMPT }
        val dailyPrompt = if (feed.prompts.isNotEmpty()) {
            feed.prompts[resolvePromptIndex(dayOfYear, feed.prompts.size)]
        } else {
            resolvedFallback
        }

        val surprise = feed.surpriseRaw?.trim()?.takeIf { it.isNotEmpty() }
        val (source, rawEntry) = when {
            surprise != null -> PersonalMessageSource.SURPRISE to surprise
            else -> {
                val todayEntries = feed.specialDateEntries.filter {
                    it.day == date.dayOfMonth && it.month == date.monthValue && it.rawText.isNotBlank()
                }
                if (todayEntries.isNotEmpty()) {
                    val dateEntry = todayEntries[Math.floorMod(date.year, todayEntries.size)]
                    PersonalMessageSource.SPECIAL_DATE to dateEntry.rawText
                } else if (feed.dailyMessages.isNotEmpty()) {
                    val dailyMsg = feed.dailyMessages[Math.floorMod(dayOfYear, feed.dailyMessages.size)]
                    PersonalMessageSource.DAILY to dailyMsg
                } else {
                    return null
                }
            }
        }

        val split = splitPromptAndMessage(
            rawEntry = rawEntry,
            dailyRotatingPrompt = dailyPrompt,
        ) ?: return null

        val signature = computeActiveSignature(
            source = source,
            date = date,
            promptText = split.promptText,
            messageText = split.messageText,
        )

        return ResolvedPersonalMessage(
            source = source,
            promptText = split.promptText,
            messageText = split.messageText,
            signature = signature,
            isCustomPrompt = split.isCustomPrompt,
        )
    }

    private data class PromptMessageSplit(
        val promptText: String,
        val messageText: String,
        val isCustomPrompt: Boolean,
    )

    private fun splitPromptAndMessage(
        rawEntry: String,
        dailyRotatingPrompt: String,
    ): PromptMessageSplit? {
        val cleaned = rawEntry.trim()
        if (cleaned.isEmpty()) return null

        val pipeIndex = cleaned.indexOf('|')
        if (pipeIndex < 0) {
            return PromptMessageSplit(
                promptText = dailyRotatingPrompt,
                messageText = cleaned,
                isCustomPrompt = false,
            )
        }

        val beforePipe = cleaned.substring(0, pipeIndex).trim()
        val afterPipe = cleaned.substring(pipeIndex + 1).trim()
        return when {
            beforePipe.isNotEmpty() && afterPipe.isNotEmpty() -> PromptMessageSplit(
                promptText = beforePipe,
                messageText = afterPipe,
                isCustomPrompt = true,
            )
            beforePipe.isEmpty() && afterPipe.isNotEmpty() -> PromptMessageSplit(
                promptText = dailyRotatingPrompt,
                messageText = afterPipe,
                isCustomPrompt = false,
            )
            beforePipe.isNotEmpty() -> PromptMessageSplit(
                promptText = dailyRotatingPrompt,
                messageText = beforePipe,
                isCustomPrompt = false,
            )
            else -> null
        }
    }

    /**
     * Assinatura determinística SHA-256 combinando origem + aviso + texto da mensagem +
     * data `yyyy-MM-dd` (no modo diário/data especial) ou apenas o conteúdo completo (em `SURPRESA:`).
     */
    fun computeActiveSignature(
        source: PersonalMessageSource,
        date: LocalDate,
        promptText: String,
        messageText: String,
    ): String {
        val payload = when (source) {
            PersonalMessageSource.SURPRISE ->
                "${source.name}\n$promptText\n$messageText"
            PersonalMessageSource.SPECIAL_DATE,
            PersonalMessageSource.DAILY ->
                "${source.name}\n$date\n$promptText\n$messageText"
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte ->
            String.format(Locale.US, "%02x", byte.toInt() and 0xFF)
        }
    }
}
