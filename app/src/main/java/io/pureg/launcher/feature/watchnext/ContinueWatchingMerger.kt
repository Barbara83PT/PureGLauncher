package io.pureg.launcher.feature.watchnext

import java.util.Locale

/**
 * Combina itens de [WatchNextContinueWatchingSource] e [SimklContinueWatchingSource] sem duplicados.
 * Quando o mesmo título existe nas duas fontes, preserva o `playbackIntentUri` direto do WatchNext
 * enriquecido com os metadados/IDs do Simkl.
 */
object ContinueWatchingMerger {

    private val TRAILING_YEAR_PATTERN = Regex("""\s*\(\d{4}\)\s*$""")
    private val NON_ALNUM_PATTERN = Regex("""[^\p{L}\p{N}]+""")

    fun merge(
        watchNextItems: List<ContinueWatchingItem>,
        simklItems: List<ContinueWatchingItem>,
    ): List<ContinueWatchingItem> {
        if (simklItems.isEmpty()) return watchNextItems
        if (watchNextItems.isEmpty()) return simklItems

        val consumedSimklIds = HashSet<Int>()

        val mergedWatchNext = watchNextItems.map { wn ->
            val matchIndex = findMatchingSimklIndex(wn, simklItems, consumedSimklIds)
            if (matchIndex >= 0) {
                consumedSimklIds.add(matchIndex)
                val sk = simklItems[matchIndex]
                wn.copy(
                    subtitle = wn.subtitle ?: sk.subtitle,
                    releaseYear = wn.releaseYear ?: sk.releaseYear,
                    progressPercent = wn.progressPercent ?: sk.progressPercent,
                    tmdbId = wn.tmdbId ?: sk.tmdbId,
                    imdbId = wn.imdbId ?: sk.imdbId,
                    simklId = wn.simklId ?: sk.simklId,
                    mediaType = wn.mediaType ?: sk.mediaType,
                )
            } else {
                wn
            }
        }

        val remainingSimkl = simklItems.filterIndexed { index, _ -> index !in consumedSimklIds }
            .sortedByDescending { it.lastEngagementMillis }

        return mergedWatchNext + remainingSimkl
    }

    private fun findMatchingSimklIndex(
        wn: ContinueWatchingItem,
        simklItems: List<ContinueWatchingItem>,
        consumed: Set<Int>,
    ): Int {
        val wnTmdb = wn.tmdbId
        if (wnTmdb != null && wnTmdb > 0) {
            val idx = simklItems.indexOfFirst { it.tmdbId == wnTmdb }
            if (idx >= 0 && idx !in consumed) return idx
        }

        val wnTitleKey = normalizeTitleKey(wn.title)
        if (wnTitleKey.isEmpty()) return -1

        var titleOnlyIdx = -1
        for (i in simklItems.indices) {
            if (i in consumed) continue
            val sk = simklItems[i]
            if (normalizeTitleKey(sk.title) != wnTitleKey) continue
            if (wn.releaseYear != null && sk.releaseYear != null) {
                if (wn.releaseYear == sk.releaseYear) return i
            } else if (titleOnlyIdx < 0) {
                titleOnlyIdx = i
            }
        }
        return titleOnlyIdx
    }

    fun normalizeTitleKey(rawTitle: String): String {
        val stripped = rawTitle.replace(TRAILING_YEAR_PATTERN, "").trim().lowercase(Locale.ROOT)
        return stripped.replace(NON_ALNUM_PATTERN, " ").trim()
    }
}
