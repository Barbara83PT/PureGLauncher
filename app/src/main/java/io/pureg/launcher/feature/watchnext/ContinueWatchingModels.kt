package io.pureg.launcher.feature.watchnext

import androidx.compose.runtime.Immutable

/**
 * Origem do item na linha "Continuar a Ver" (preparada para a Fase 2 com SIMKL).
 */
enum class ContinueWatchingSourceType {
    WATCH_NEXT,
    SIMKL,
}

/**
 * Modelo de domínio unificado para a experiência Cinema Hero de "Continuar a Ver".
 */
@Immutable
data class ContinueWatchingItem(
    val id: String,
    val source: ContinueWatchingSourceType,
    val title: String,
    val subtitle: String? = null,
    val releaseYear: Int? = null,
    val progressPercent: Int? = null,
    val rating: Double? = null,
    val genres: List<String> = emptyList(),
    val overview: String? = null,
    val packageName: String,
    val appLabel: String = packageName,
    val playbackIntentUri: String? = null,
    val fallbackImageUri: String? = null,
    val tmdbId: Int? = null,
    val imdbId: String? = null,
    val simklId: Long? = null,
    val mediaType: String? = null,
    val backdropUrl: String? = null,
    val posterUrl: String? = null,
    val logoUrl: String? = null,
    val lastEngagementMillis: Long = 0L,
) {
    val preferredHeroBackdropUrl: String?
        get() = backdropUrl ?: fallbackImageUri

    val preferredPosterUrl: String?
        get() = posterUrl ?: fallbackImageUri ?: backdropUrl
}
