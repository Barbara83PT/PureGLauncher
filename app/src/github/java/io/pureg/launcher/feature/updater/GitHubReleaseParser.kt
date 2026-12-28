package io.pureg.launcher.feature.updater

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Interpreta respostas JSON da API de Releases do GitHub e seleciona o APK oficial assinado da PureG Launcher.
 */
object GitHubReleaseParser {
    private val sha256Regex = Regex("\\b([a-fA-F0-9]{64})\\b")
    private val versionCodeRegex = Regex("(?i)\\bversion[_\\s-]?code\\s*[:=]\\s*(\\d+)")

    fun parseLatestRelease(
        jsonText: String,
        allowDebugFallback: Boolean = io.pureg.launcher.BuildConfig.DEBUG,
    ): GitHubReleaseInfo? {
        return runCatching {
            parseReleaseObject(JSONObject(jsonText), allowDebugFallback = allowDebugFallback)
        }.getOrNull()
    }

    fun parseReleasesList(
        jsonArrayText: String,
        allowDebugFallback: Boolean = io.pureg.launcher.BuildConfig.DEBUG,
    ): GitHubReleaseInfo? {
        return runCatching {
            val array = JSONArray(jsonArrayText)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optBoolean("draft", false) || obj.optBoolean("prerelease", false)) continue
                val parsed = parseReleaseObject(obj, allowDebugFallback = allowDebugFallback)
                if (parsed != null) return@runCatching parsed
            }
            null
        }.getOrNull()
    }

    fun parseReleaseObject(
        root: JSONObject,
        allowDebugFallback: Boolean = io.pureg.launcher.BuildConfig.DEBUG,
    ): GitHubReleaseInfo? {
        val tagName = root.optString("tag_name").trim()
        if (tagName.isEmpty()) return null

        val releaseName = root.optString("name").trim().ifEmpty { tagName }
        val publishedAt = root.optString("published_at").trim()
        val notes = root.optString("body").orEmpty()
        val assetsArray = root.optJSONArray("assets") ?: return null

        val compatibleAssets = ArrayList<GitHubReleaseAsset>()
        val checksumAssetUrl = findChecksumAssetUrl(assetsArray)
        for (i in 0 until assetsArray.length()) {
            val item = assetsArray.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            val lowerName = name.lowercase(Locale.ROOT)
            if (!lowerName.endsWith(".apk")) continue
            if ("debloat" in lowerName || "unsigned" in lowerName) continue

            val apiUrl = item.optString("url").trim().ifEmpty {
                item.optString("browser_download_url").trim()
            }
            if (!apiUrl.startsWith("https://")) continue

            compatibleAssets.add(
                GitHubReleaseAsset(
                    name = name,
                    apiUrl = apiUrl,
                    sizeBytes = item.optLong("size", 0L),
                    contentType = item.optString("content_type", "application/vnd.android.package-archive"),
                    // Ordem de preferência do hash esperado:
                    // 1) `digest` da própria API (sha256:... — preenchido pelo GitHub a partir
                    //    do upload, logo presente em releases atuais sem tocar nas antigas);
                    // 2) hash escrito no corpo/notas da release;
                    // 3) asset SHA256SUMS resolvido no download (GitHubReleaseClient).
                    expectedSha256 = extractDigestSha256(item.optString("digest"))
                        ?: extractSha256ForAsset(notes, name),
                    checksumUrl = checksumAssetUrl,
                ),
            )
        }

        val nonPlayStoreAssets = compatibleAssets.filterNot { asset ->
            val lower = asset.name.lowercase(Locale.ROOT)
            "playstore" in lower || "play-store" in lower
        }
        val baseCandidates = nonPlayStoreAssets.ifEmpty { compatibleAssets }
        val candidates = if (allowDebugFallback) {
            baseCandidates
        } else {
            baseCandidates.filterNot { "-debug" in it.name.lowercase(Locale.ROOT) }
        }
        val apkAsset = candidates.firstOrNull {
            val lower = it.name.lowercase(Locale.ROOT)
            "github" in lower && "-debug" !in lower
        }
            ?: candidates.firstOrNull {
                val lower = it.name.lowercase(Locale.ROOT)
                "standard" in lower && "-debug" !in lower
            }
            ?: candidates.firstOrNull { "-debug" !in it.name.lowercase(Locale.ROOT) }
            ?: candidates.firstOrNull()
            ?: return null
        return GitHubReleaseInfo(
            tagName = tagName,
            releaseName = releaseName,
            publishedAt = publishedAt,
            notes = notes,
            apkAsset = apkAsset,
            targetVersionCode = extractVersionCode(notes),
        )
    }

    /**
     * Interpreta a resposta JSON de `/releases/latest` do repositório da app complementar
     * **PureG Clean Debloat** (`Barbara83PT/PureGCleanDebloat`), aceitando o APK de release
     * (ex.: `PureGCleanDebloat-TV.apk`) e associando `SHA256SUMS` / `SHA256SUMS.txt` se publicado.
     */
    fun parseCompanionRelease(
        jsonText: String,
        allowDebugFallback: Boolean = io.pureg.launcher.BuildConfig.DEBUG,
    ): GitHubReleaseInfo? {
        return runCatching {
            parseCompanionReleaseObject(JSONObject(jsonText), allowDebugFallback = allowDebugFallback)
        }.getOrNull()
    }

    fun parseCompanionReleasesList(
        jsonArrayText: String,
        allowDebugFallback: Boolean = io.pureg.launcher.BuildConfig.DEBUG,
    ): GitHubReleaseInfo? {
        return runCatching {
            val array = JSONArray(jsonArrayText)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optBoolean("draft", false) || obj.optBoolean("prerelease", false)) continue
                val parsed = parseCompanionReleaseObject(obj, allowDebugFallback = allowDebugFallback)
                if (parsed != null) return@runCatching parsed
            }
            null
        }.getOrNull()
    }

    fun parseCompanionReleaseObject(
        root: JSONObject,
        allowDebugFallback: Boolean = io.pureg.launcher.BuildConfig.DEBUG,
    ): GitHubReleaseInfo? {
        val tagName = root.optString("tag_name").trim()
        if (tagName.isEmpty()) return null

        val releaseName = root.optString("name").trim().ifEmpty { tagName }
        val publishedAt = root.optString("published_at").trim()
        val notes = root.optString("body").orEmpty()
        val assetsArray = root.optJSONArray("assets") ?: return null

        val compatibleAssets = ArrayList<GitHubReleaseAsset>()
        val checksumAssetUrl = findChecksumAssetUrl(assetsArray)
        for (i in 0 until assetsArray.length()) {
            val item = assetsArray.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            val lowerName = name.lowercase(Locale.ROOT)
            if (!lowerName.endsWith(".apk")) continue
            if ("unsigned" in lowerName) continue

            val apiUrl = item.optString("url").trim().ifEmpty {
                item.optString("browser_download_url").trim()
            }
            if (!apiUrl.startsWith("https://")) continue

            compatibleAssets.add(
                GitHubReleaseAsset(
                    name = name,
                    apiUrl = apiUrl,
                    sizeBytes = item.optLong("size", 0L),
                    contentType = item.optString("content_type", "application/vnd.android.package-archive"),
                    expectedSha256 = extractDigestSha256(item.optString("digest"))
                        ?: extractSha256ForAsset(notes, name),
                    checksumUrl = checksumAssetUrl,
                ),
            )
        }

        val candidates = if (allowDebugFallback) {
            compatibleAssets
        } else {
            compatibleAssets.filterNot { "-debug" in it.name.lowercase(Locale.ROOT) }
        }
        val apkAsset = candidates.firstOrNull {
            val lower = it.name.lowercase(Locale.ROOT)
            ("cleandebloat" in lower || "cleanyourtv" in lower) && "-debug" !in lower
        }
            ?: candidates.firstOrNull { "-debug" !in it.name.lowercase(Locale.ROOT) }
            ?: candidates.firstOrNull()
            ?: return null

        return GitHubReleaseInfo(
            tagName = tagName,
            releaseName = releaseName,
            publishedAt = publishedAt,
            notes = notes,
            apkAsset = apkAsset,
            targetVersionCode = extractVersionCode(notes),
        )
    }

    /**
     * Extrai opcionalmente um `versionCode` inteiro se publicado nas notas da release
     * (ex.: `versionCode: 27` ou `version_code=27`). A validação final após download
     * continua sempre a usar o `versionCode` real lido do APK.
     */
    fun extractVersionCode(body: String?): Int? {
        if (body.isNullOrBlank()) return null
        return versionCodeRegex.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }
    }

    fun extractSha256ForAsset(body: String, assetName: String): String? {
        if (body.isBlank() || assetName.isBlank()) return null
        val targetLower = assetName.lowercase(Locale.ROOT)
        for (line in body.lineSequence()) {
            val lowerLine = line.lowercase(Locale.ROOT)
            if (targetLower !in lowerLine) continue
            val match = sha256Regex.find(line)
            if (match != null) {
                return match.groupValues[1].lowercase(Locale.ROOT)
            }
        }
        return null
    }

    /**
     * Extrai o SHA-256 do campo `digest` da API de Releases do GitHub
     * (formato `sha256:<hex>`). Devolve `null` para valores vazios, outros algoritmos
     * (`md5:...`, `sha1:...`) ou hex malformado — nunca lança.
     */
    fun extractDigestSha256(digestRaw: String?): String? {
        if (digestRaw.isNullOrBlank()) return null
        val trimmed = digestRaw.trim()
        val hex = when {
            trimmed.startsWith("sha256:", ignoreCase = true) -> trimmed.substringAfter(':').trim()
            sha256Regex.matches(trimmed) -> trimmed
            else -> return null
        }
        return if (sha256Regex.matches(hex)) hex.lowercase(Locale.ROOT) else null
    }

    /** URL do asset de hashes (`SHA256SUMS`) publicado na release, se existir. */
    private fun findChecksumAssetUrl(assetsArray: JSONArray): String? {
        for (i in 0 until assetsArray.length()) {
            val item = assetsArray.optJSONObject(i) ?: continue
            val name = item.optString("name").trim().lowercase(Locale.ROOT)
            if (!name.startsWith("sha256sums")) continue
            val apiUrl = item.optString("url").trim().ifEmpty {
                item.optString("browser_download_url").trim()
            }
            if (apiUrl.startsWith("https://")) return apiUrl
        }
        return null
    }

    /**
     * Extrai o hash de um ficheiro de hashes no formato `sha256sum` (linhas
     * `<hash>  <ficheiro>`), aceitando também o prefixo `dist/` das notas de release.
     */
    fun extractSha256FromChecksumFile(checksumFile: String, assetName: String): String? {
        if (checksumFile.isBlank() || assetName.isBlank()) return null
        val targetName = assetName.substringAfterLast('/').lowercase(Locale.ROOT)
        for (line in checksumFile.lineSequence()) {
            val match = sha256Regex.find(line) ?: continue
            val fileName = line.substringAfter(match.value).trim()
                .removePrefix("*")
                .substringAfterLast('/')
                .lowercase(Locale.ROOT)
            if (fileName == targetName) {
                return match.groupValues[1].lowercase(Locale.ROOT)
            }
        }
        return null
    }

    /**
     * Item estruturado de uma nota de release pronta a renderizar na TV.
     */
    sealed interface ReleaseNoteEntry {
        data class Heading(val text: String) : ReleaseNoteEntry
        data class Bullet(val lead: String?, val text: String) : ReleaseNoteEntry
        data class Paragraph(val text: String) : ReleaseNoteEntry
    }

    private val markdownLinkRegex = Regex("\\[([^\\]]+)]\\(([^)]+)\\)")
    private val markdownImageRegex = Regex("!\\[([^\\]]*)]\\(([^)]+)\\)")
    private val markdownAutoLinkRegex = Regex("<(https?://[^>]+)>")
    private val boldLeadBulletRegex = Regex("^\\*\\*(.+?)(?::\\*\\*|\\*\\*:)\\s+(.+)$")
    private val italicAsteriskRegex = Regex("(?<!\\*)\\*([^\\s*](?:.*?[^\\s*])?)\\*(?!\\*)")
    private val italicUnderscoreRegex = Regex("(?<=^|\\s)_([^\\s_](?:.*?[^\\s_])?)_(?=$|[\\s.,;:!?])")
    private val numberedListRegex = Regex("^\\d+[.)]\\s+")

    /**
     * Interpreta as notas de release Markdown numa lista limpa de secções, tópicos e parágrafos
     * para apresentação legível na TV, removendo a secção técnica `### Hashes SHA-256`, blocos de
     * código, hashes hexadecimais, links `[texto](url)` e marcadores Markdown crus.
     */
    fun parseReadableReleaseNoteEntries(rawNotes: String): List<ReleaseNoteEntry> {
        if (rawNotes.isBlank()) return emptyList()
        val entries = ArrayList<ReleaseNoteEntry>()
        var skippingShaSection = false
        var insideCodeBlock = false
        for (rawLine in rawNotes.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("```")) {
                insideCodeBlock = !insideCodeBlock
                continue
            }
            if (trimmed.startsWith("#")) {
                val headingText = cleanInlineMarkdown(trimmed.trimStart('#').trim())
                val lowerHeading = headingText.lowercase(Locale.ROOT)
                if ("sha-256" in lowerHeading || "sha256" in lowerHeading || "checksum" in lowerHeading) {
                    skippingShaSection = true
                    continue
                }
                skippingShaSection = false
                // Omite cabeçalho redundante com o nome/versão da app no topo se for o 1.º
                if (entries.isEmpty() && lowerHeading.startsWith("pureg launcher")) {
                    continue
                }
                if (headingText.isNotBlank()) {
                    entries.add(ReleaseNoteEntry.Heading(headingText))
                }
                continue
            }
            if (skippingShaSection || insideCodeBlock) continue
            if (trimmed.isEmpty()) continue
            if (sha256Regex.containsMatchIn(trimmed)) continue
            val lowerLine = trimmed.lowercase(Locale.ROOT)
            if (lowerLine.contains("verifica o hash deste ficheiro") ||
                lowerLine.contains("verifies this file's hash")
            ) {
                continue
            }
            if (trimmed == "---" || trimmed == "***" || trimmed == "___") continue

            val unquoted = trimmed.removePrefix(">").trim()
            if (unquoted.isEmpty()) continue

            val isBullet = Regex("^[-*+]\\s+").containsMatchIn(unquoted) ||
                unquoted.startsWith("• ") ||
                numberedListRegex.containsMatchIn(unquoted)
            if (isBullet) {
                val content = unquoted
                    .replace(Regex("^[-*+]\\s+"), "")
                    .removePrefix("• ")
                    .replace(numberedListRegex, "")
                    .trim()
                val leadMatch = boldLeadBulletRegex.matchEntire(content)
                if (leadMatch != null) {
                    val rawLead = cleanInlineMarkdown(leadMatch.groupValues[1].trim()).trimEnd(':')
                    val body = cleanInlineMarkdown(leadMatch.groupValues[2].trim())
                    when {
                        rawLead.isNotBlank() && body.isNotBlank() ->
                            entries.add(ReleaseNoteEntry.Bullet(lead = rawLead, text = body))
                        rawLead.isNotBlank() ->
                            entries.add(ReleaseNoteEntry.Bullet(lead = null, text = rawLead))
                        body.isNotBlank() ->
                            entries.add(ReleaseNoteEntry.Bullet(lead = null, text = body))
                    }
                } else {
                    val cleaned = cleanInlineMarkdown(content)
                    if (cleaned.isNotBlank()) {
                        entries.add(ReleaseNoteEntry.Bullet(lead = null, text = cleaned))
                    }
                }
                continue
            }

            val cleanedParagraph = cleanInlineMarkdown(unquoted)
            if (cleanedParagraph.isNotBlank()) {
                entries.add(ReleaseNoteEntry.Paragraph(cleanedParagraph))
            }
        }
        return entries
    }

    /**
     * Extrai um resumo legível das notas de release Markdown, removendo a secção técnica
     * `### Hashes SHA-256` (e blocos de código/linhas de hashes SHA-256) para apresentação
     * limpa na TV.
     */
    fun extractReadableReleaseNotes(rawNotes: String): String {
        val entries = parseReadableReleaseNoteEntries(rawNotes)
        if (entries.isEmpty()) return ""
        val lines = ArrayList<String>(entries.size)
        entries.forEachIndexed { index, entry ->
            when (entry) {
                is ReleaseNoteEntry.Heading -> {
                    if (index > 0 && lines.lastOrNull()?.isNotEmpty() == true) {
                        lines.add("")
                    }
                    lines.add(entry.text)
                }
                is ReleaseNoteEntry.Bullet -> {
                    val formatted = if (!entry.lead.isNullOrBlank()) {
                        "• ${entry.lead}: ${entry.text}"
                    } else {
                        "• ${entry.text}"
                    }
                    lines.add(formatted)
                }
                is ReleaseNoteEntry.Paragraph -> lines.add(entry.text)
            }
        }
        return lines.joinToString("\n")
    }

    private fun cleanInlineMarkdown(text: String): String {
        if (text.isBlank()) return ""
        return text
            .replace(markdownImageRegex, "$1")
            .replace(markdownLinkRegex, "$1")
            .replace(markdownAutoLinkRegex, "$1")
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace(italicAsteriskRegex, "$1")
            .replace(italicUnderscoreRegex, "$1")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }
}
