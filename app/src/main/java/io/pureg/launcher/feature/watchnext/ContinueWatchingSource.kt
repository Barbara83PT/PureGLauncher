package io.pureg.launcher.feature.watchnext

import kotlin.math.roundToInt

/**
 * Abstração de origem de dados para "Continuar a Ver" (Fase 1: WatchNext; Fase 2: SIMKL).
 */
interface ContinueWatchingSource {
    val sourceType: ContinueWatchingSourceType
    suspend fun loadItems(): List<ContinueWatchingItem>
}

/**
 * Implementação Fase 1 baseada nos programas de [TvContractCompat.WatchNextPrograms]
 * fornecidos pelo [WatchNextRepository].
 */
class WatchNextContinueWatchingSource(
    private val watchNextRepository: WatchNextRepository,
) : ContinueWatchingSource {

    override val sourceType: ContinueWatchingSourceType = ContinueWatchingSourceType.WATCH_NEXT

    override suspend fun loadItems(): List<ContinueWatchingItem> {
        return watchNextRepository.data.value.items.map { it.toContinueWatchingItem() }
    }
}

private val TRAILING_YEAR_REGEX = Regex("""\((\d{4})\)\s*$""")

/**
 * Converte um [WatchNextProgramItem] no modelo unificado [ContinueWatchingItem].
 */
fun WatchNextProgramItem.toContinueWatchingItem(): ContinueWatchingItem {
    val seasonNum = seasonNumber?.trim()?.takeIf { it.isNotEmpty() }
    val episodeNum = episodeNumber?.trim()?.takeIf { it.isNotEmpty() }
    val epCode = when {
        seasonNum != null && episodeNum != null -> "T${seasonNum} · E${episodeNum}"
        episodeNum != null -> "E${episodeNum}"
        else -> null
    }
    val epTitle = episodeTitle?.trim()?.takeIf { it.isNotEmpty() }
    val formattedSubtitle = listOfNotNull(epCode, epTitle)
        .joinToString(" · ")
        .takeIf { it.isNotEmpty() }

    val extractedYear = TRAILING_YEAR_REGEX.find(title.trim())
        ?.groupValues
        ?.getOrNull(1)
        ?.toIntOrNull()
        ?.takeIf { it in 1900..2100 }

    val percent = progressFraction
        ?.takeIf { !it.isNaN() && it > 0f }
        ?.let { (it * 100f).roundToInt().coerceIn(1, 100) }

    return ContinueWatchingItem(
        id = id,
        source = ContinueWatchingSourceType.WATCH_NEXT,
        title = title.trim(),
        subtitle = formattedSubtitle,
        releaseYear = extractedYear,
        progressPercent = percent,
        rating = null,
        genres = emptyList(),
        overview = null,
        packageName = packageName,
        appLabel = appLabel,
        playbackIntentUri = intentUri,
        fallbackImageUri = posterUri,
        tmdbId = null,
        backdropUrl = null,
        logoUrl = null,
        lastEngagementMillis = lastEngagementMillis,
    )
}
