package io.pureg.launcher.feature.updater

/**
 * Comparação semântica de versões entre a versão instalada e a tag de release no GitHub.
 */
object GitHubVersionComparator {
    private val repoSlugRegex = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")
    private val numericVersionRegex = Regex("^(\\d+(?:\\.\\d+)*)")
    private val preReleaseRegex = Regex(
        "-(alpha|a|beta|b|rc|pre|preview|dev)(?:[.\\-_]?(\\d+))?$",
        RegexOption.IGNORE_CASE,
    )

    fun normalizeVersion(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('+')
            .trim()
        return numericVersionRegex.find(cleaned)?.groupValues?.get(1) ?: ""
    }

    fun parseSegments(raw: String): List<Int> {
        val normalized = normalizeVersion(raw)
        if (normalized.isEmpty()) return listOf(0)
        return normalized.split('.').map { part ->
            part.toIntOrNull() ?: 0
        }
    }

    private fun parsePreReleaseRank(raw: String): Pair<Int, Int>? {
        val cleaned = raw.trim().substringBefore('+')
        val match = preReleaseRegex.find(cleaned) ?: return null
        val kind = when (match.groupValues[1].lowercase()) {
            "dev" -> 1
            "alpha", "a" -> 2
            "beta", "b" -> 3
            "pre", "preview" -> 4
            "rc" -> 5
            else -> 0
        }
        val num = match.groupValues.getOrNull(2)?.toIntOrNull() ?: 0
        return kind to num
    }

    fun compareVersions(left: String, right: String): Int {
        val leftParts = parseSegments(left)
        val rightParts = parseSegments(right)
        val count = maxOf(leftParts.size, rightParts.size)
        for (i in 0 until count) {
            val l = leftParts.getOrElse(i) { 0 }
            val r = rightParts.getOrElse(i) { 0 }
            if (l != r) return l.compareTo(r)
        }
        val leftPre = parsePreReleaseRank(left)
        val rightPre = parsePreReleaseRank(right)
        return when {
            leftPre == null && rightPre == null -> 0
            leftPre == null -> 1
            rightPre == null -> -1
            leftPre.first != rightPre.first -> leftPre.first.compareTo(rightPre.first)
            else -> leftPre.second.compareTo(rightPre.second)
        }
    }

    fun isRemoteNewer(currentVersion: String, remoteTag: String): Boolean {
        return compareVersions(remoteTag, currentVersion) > 0
    }

    fun normalizeRepoSlug(raw: String): String {
        var cleaned = raw.trim()
            .removeSurrounding("\"")
            .removeSurrounding("'")
            .trim()
        if (cleaned.startsWith("git@github.com:", ignoreCase = true)) {
            cleaned = cleaned.substringAfter(':')
        } else {
            cleaned = cleaned
                .removePrefix("https://")
                .removePrefix("http://")
            if (cleaned.startsWith("github.com/", ignoreCase = true)) {
                cleaned = cleaned.substring("github.com/".length)
            }
        }
        cleaned = cleaned.trim('/').removeSuffix(".git")
        val segments = cleaned.split('/').filter { it.isNotBlank() }
        return if (segments.size >= 2) "${segments[0]}/${segments[1]}" else cleaned
    }

    fun isValidRepoSlug(slug: String): Boolean {
        val trimmed = slug.trim()
        if (".." in trimmed) return false
        return repoSlugRegex.matches(trimmed)
    }
}
