package io.pureg.launcher.feature.watchnext

/**
 * Planeador puro (testável na JVM) para orquestração em lote do enriquecimento TMDB
 * dos primeiros 18 cartões em formato Póster, deduplicado por conjunto de IDs + configuração.
 *
 * Evita que emissões não relacionadas (relógio, estado Hero, listas noutras filas) cancelem
 * ou reiniciem pedidos TMDB em curso.
 */
internal object TmdbPosterBatchPlanner {

    const val MAX_BATCH_ITEMS: Int = 18
    const val EMIT_BATCH_SIZE: Int = 6

    data class PosterBatchSignature(
        val cardFormat: WatchNextCardFormat,
        val programIds: List<String>,
        val token: String,
        val enabled: Boolean,
    )

    fun buildBatchSignature(
        cardFormat: WatchNextCardFormat,
        shelves: List<WatchNextServiceShelf>,
        token: String,
        enabled: Boolean,
    ): PosterBatchSignature = PosterBatchSignature(
        cardFormat = cardFormat,
        programIds = shelves.asSequence()
            .flatMap { it.items.asSequence() }
            .map { it.id }
            .take(MAX_BATCH_ITEMS)
            .toList(),
        token = token,
        enabled = enabled,
    )

    fun collectKnownPosterUrls(
        shelves: List<WatchNextServiceShelf>,
        continueWatchingItems: List<ContinueWatchingItem>,
        existing: Map<String, String>,
        cardFormat: WatchNextCardFormat = WatchNextCardFormat.POSTER,
    ): Map<String, String> {
        val result = LinkedHashMap(existing)
        shelves.asSequence()
            .flatMap { it.items.asSequence() }
            .forEach { prog ->
                if (!result.containsKey(prog.id)) {
                    val matched = continueWatchingItems.firstOrNull { item ->
                        item.id == prog.id ||
                            (item.packageName == prog.packageName && item.title == prog.title)
                    }
                    val knownArtwork = when (cardFormat) {
                        WatchNextCardFormat.POSTER -> matched?.posterUrl?.takeIf { it.isNotBlank() }
                        WatchNextCardFormat.LANDSCAPE -> matched?.backdropUrl?.takeIf { it.isNotBlank() }
                    }
                    if (knownArtwork != null) {
                        result[prog.id] = knownArtwork
                    }
                }
            }
        return result
    }

    fun selectMissingPrograms(
        shelves: List<WatchNextServiceShelf>,
        continueWatchingItems: List<ContinueWatchingItem>,
        knownUrls: Map<String, String>,
        limit: Int = MAX_BATCH_ITEMS,
    ): List<Pair<WatchNextProgramItem, ContinueWatchingItem>> = buildList {
        for (prog in shelves.asSequence().flatMap { it.items.asSequence() }.take(limit)) {
            if (knownUrls.containsKey(prog.id)) continue
            val baseItem = continueWatchingItems.firstOrNull { item ->
                item.id == prog.id ||
                    (item.packageName == prog.packageName && item.title == prog.title)
            } ?: prog.toContinueWatchingItem()
            add(prog to baseItem)
        }
    }
}
