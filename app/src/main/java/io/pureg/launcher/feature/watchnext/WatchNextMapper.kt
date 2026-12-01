package io.pureg.launcher.feature.watchnext

import java.util.Locale

/**
 * Regras puras e 100% dinâmicas para descoberta, priorização, agrupamento por serviço
 * e diagnóstico de "Continuar a Ver", sem listas fechadas de marcas.
 */
object WatchNextMapper {

    const val WATCH_NEXT_TYPE_CONTINUE = 0
    const val WATCH_NEXT_TYPE_NEXT = 1
    const val WATCH_NEXT_TYPE_NEW = 2
    const val WATCH_NEXT_TYPE_WATCHLIST = 3

    const val MAX_ITEMS_PER_SERVICE_WATCH_NEXT = 16
    const val MAX_ITEMS_PER_SERVICE_PREVIEW_FALLBACK = 12
    private const val MAX_FLAT_MERGED_ITEMS = 30

    private val CONTINUE_CHANNEL_NAMES = setOf(
        "continue watching",
        "continuar a ver",
        "continuar assistindo",
        "continue assistindo",
        "seguir viendo",
        "seguir mirando",
        "continuar viendo",
        "assistir a seguir",
        "reprendre la lecture",
        "weitersehen",
        "continua a guardare",
        "verder kijken",
        "fortsätt titta",
        "продолжить просмотр",
        "watch next",
        "up next",
        "in progress",
        "em curso",
        "em andamento",
        "my stuff",
        "os meus programas",
        "meus programas",
        "os meus conteúdos",
    )

    private val CONTINUE_CHANNEL_SUBSTRINGS = listOf(
        "continue watching",
        "continuar",
        "watch next",
        "my stuff",
        "os meus programas",
        "meus programas",
        "seguir viendo",
        "up next",
        "reprendre la lecture",
        "weitersehen",
        "continua a guardare",
        "verder kijken",
    )

    private val ALLOWED_ARTWORK_SCHEMES = setOf(
        "https",
        "http",
        "content",
        "android.resource",
    )

    // Usado apenas pela grelha Aplicações (AppOrganizer) para sugerir a categoria visual "Streaming & TV".
    // O motor Continuar a Ver é 100% dinâmico e nunca usa esta lista como filtro.
    private val APP_TAB_STREAMING_KEYWORDS = listOf(
        "netflix",
        "amazon.avod",
        "amazonvideo",
        "primevideo",
        "hbo",
        "wbd.stream",
        "disney",
        "apple.atve",
        "skyshowtime",
        "crunchyroll",
        "youtube",
        "plex",
        "jellyfin",
        "emby",
        "kodi",
        "stremio",
        "nuvio",
        "syncler",
        "weyd",
        "cloudstream",
        "rtp.play",
        "opto",
        "tviplayer",
    )

    fun isKnownStreamingPackage(packageName: String): Boolean {
        val lower = packageName.lowercase(Locale.ROOT)
        return APP_TAB_STREAMING_KEYWORDS.any { keyword -> lower.contains(keyword) }
    }

    /**
     * Identifica canais de pré-visualização dedicados a "Continuar a Ver" / "Watch Next" / "My Stuff"
     * em múltiplos idiomas para lhes dar prioridade face a canais promocionais.
     */
    fun isContinueWatchingChannelName(displayName: String?): Boolean {
        val normalized = displayName?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (normalized.isEmpty()) return false
        if (normalized in CONTINUE_CHANNEL_NAMES) return true
        return CONTINUE_CHANNEL_SUBSTRINGS.any { token -> normalized.contains(token) }
    }

    /**
     * Seleciona arte preferindo thumbnail panorâmico antes de poster, validando esquemas seguros.
     * Devolve `null` quando não existir arte (sem descartar o item).
     */
    fun chooseArtworkUri(posterArtUri: String?, thumbnailUri: String?): String? {
        return sanitizeArtworkUri(thumbnailUri) ?: sanitizeArtworkUri(posterArtUri)
    }

    fun sanitizeArtworkUri(rawUri: String?): String? {
        val trimmed = rawUri?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx <= 0) return null
        val scheme = trimmed.substring(0, colonIdx).lowercase(Locale.ROOT)
        return if (scheme in ALLOWED_ARTWORK_SCHEMES) trimmed else null
    }

    /**
     * Registos de `watch_next_program` com posição iniciada (> 0) ou tipo explicitamente `CONTINUE`.
     */
    fun isPriorityWatchNextEntry(watchNextType: Int?, positionMillis: Long): Boolean {
        return positionMillis > 0L || watchNextType == WATCH_NEXT_TYPE_CONTINUE
    }

    /**
     * Entradas marcadas explicitamente como "Watchlist" sem reprodução iniciada (< 1 s) são ignoradas;
     * registos com `last_engagement_time_utc_millis == 0` ou `null` nunca são descartados.
     */
    fun isWatchlistWithoutProgress(watchNextType: Int?, positionMillis: Long): Boolean {
        return watchNextType == WATCH_NEXT_TYPE_WATCHLIST && positionMillis < 1_000L
    }

    fun computeProgressFraction(positionMillis: Long, durationMillis: Long): Float? {
        if (durationMillis <= 0L || positionMillis <= 0L) return null
        return (positionMillis.toFloat() / durationMillis.toFloat()).coerceIn(0.02f, 0.99f)
    }

    /**
     * Agrupa dinamicamente os conteúdos por `packageName` (sem whitelists fechadas e sem monopólio):
     * - Prioriza registos de `watch_next_program` com progresso real ou `WATCH_NEXT_TYPE_CONTINUE`,
     *   mantendo registos com `lastEngagementMillis == 0L`.
     * - Se um serviço ativo tiver 0 itens em `watch_next_program` e `includePreviewFallback == true`,
     *   usa fallback inteligente de `preview_program` (até 12 itens), priorizando canais "Continue / Watch Next / My Stuff".
     * - Ordena as filas pela atividade mais recente.
     */
    fun buildServiceShelves(
        watchNextItems: List<WatchNextProgramItem>,
        previewChannelItems: List<WatchNextProgramItem>,
        includePreviewFallback: Boolean,
        disabledPackages: Set<String> = emptySet(),
        serviceCandidatesByPackage: Map<String, WatchNextServiceCandidate> = emptyMap(),
        providerMetaByPackage: Map<String, WatchNextPackageStats> = emptyMap(),
        selfPackageName: String = "",
        maxWatchNextPerService: Int = MAX_ITEMS_PER_SERVICE_WATCH_NEXT,
        maxPreviewFallbackPerService: Int = MAX_ITEMS_PER_SERVICE_PREVIEW_FALLBACK,
    ): List<WatchNextServiceShelf> {
        val watchNextByPackage = watchNextItems
            .asSequence()
            .filter { item -> isEligiblePackage(item.packageName, disabledPackages, selfPackageName) }
            .groupBy { it.packageName }

        val previewByPackage = if (includePreviewFallback) {
            previewChannelItems
                .asSequence()
                .filter { item -> isEligiblePackage(item.packageName, disabledPackages, selfPackageName) }
                .groupBy { it.packageName }
        } else {
            emptyMap()
        }

        val activePackages = LinkedHashSet<String>()
        activePackages.addAll(watchNextByPackage.keys)
        activePackages.addAll(previewByPackage.keys)

        val candidates = ArrayList<ShelfBuildEntry>(activePackages.size)
        for (pkg in activePackages) {
            val wnItems = deduplicateSorted(
                watchNextByPackage[pkg].orEmpty().sortedWith(WATCH_NEXT_ITEM_COMPARATOR),
            ).take(maxWatchNextPerService)

            val usesWatchNext = wnItems.isNotEmpty()
            val shelfItems = if (usesWatchNext) {
                wnItems
            } else if (includePreviewFallback) {
                deduplicateSorted(
                    previewByPackage[pkg].orEmpty().sortedWith(PREVIEW_ITEM_COMPARATOR),
                ).take(maxPreviewFallbackPerService)
            } else {
                emptyList()
            }

            if (shelfItems.isEmpty()) continue

            val appCandidate = serviceCandidatesByPackage[pkg]
            val providerMeta = providerMetaByPackage[pkg]
            val appLabel = appCandidate?.appLabel?.takeIf { it.isNotBlank() }
                ?: providerMeta?.appLabel?.takeIf { it.isNotBlank() }
                ?: shelfItems.firstOrNull { it.appLabel.isNotBlank() }?.appLabel
                ?: pkg
            val activityName = appCandidate?.activityName?.takeIf { it.isNotBlank() }
                ?: providerMeta?.activityName.orEmpty()
            val hasTvBanner = (appCandidate?.hasTvBanner == true) || (providerMeta?.hasTvBanner == true)
            val latestEngagement = shelfItems.maxOfOrNull { it.lastEngagementMillis } ?: 0L
            val hasRealProgress = shelfItems.any { it.isPriorityWatchNext || (it.progressFraction ?: 0f) > 0f }

            candidates.add(
                ShelfBuildEntry(
                    shelf = WatchNextServiceShelf(
                        packageName = pkg,
                        appLabel = appLabel,
                        activityName = activityName,
                        hasTvBanner = hasTvBanner,
                        items = shelfItems,
                        latestEngagementMillis = latestEngagement,
                        hasWatchNextItems = usesWatchNext,
                        watchNextRawCount = providerMeta?.watchNextCount ?: wnItems.size,
                        previewRawCount = providerMeta?.previewCount ?: previewByPackage[pkg]?.size ?: 0,
                    ),
                    hasRealProgress = hasRealProgress,
                ),
            )
        }

        return candidates
            .sortedWith(SHELF_ORDER_COMPARATOR)
            .map { it.shelf }
    }

    /**
     * Descobre dinamicamente os serviços disponíveis para gestão nas Definições:
     * inclui qualquer app instalada que tenha registos no `TvProvider`
     * OU peça `WRITE_EPG_DATA` OU pertença a `ApplicationInfo.CATEGORY_VIDEO`.
     * Novos pacotes ficam ativos por defeito (ausentes de `disabledPackages`).
     */
    fun buildDetectedServices(
        installedCandidates: List<WatchNextServiceCandidate>,
        providerMetaByPackage: Map<String, WatchNextPackageStats>,
        disabledPackages: Set<String>,
        selfPackageName: String = "",
    ): List<WatchNextServiceSettingItem> {
        val mergedPackages = LinkedHashMap<String, WatchNextServiceCandidate>()

        for (candidate in installedCandidates) {
            val pkg = candidate.packageName.trim()
            if (pkg.isEmpty() || pkg == selfPackageName) continue
            val hasProviderRows = pkg in providerMetaByPackage
            if (hasProviderRows || candidate.requestsWriteEpgData || candidate.isVideoCategory) {
                mergedPackages[pkg] = candidate
            }
        }

        for ((pkg, stats) in providerMetaByPackage) {
            val cleanPkg = pkg.trim()
            if (cleanPkg.isEmpty() || cleanPkg == selfPackageName) continue
            if (cleanPkg !in mergedPackages) {
                mergedPackages[cleanPkg] = WatchNextServiceCandidate(
                    packageName = cleanPkg,
                    appLabel = stats.appLabel,
                    activityName = stats.activityName,
                    hasTvBanner = stats.hasTvBanner,
                    requestsWriteEpgData = false,
                    isVideoCategory = false,
                )
            }
        }

        return mergedPackages.values
            .map { candidate ->
                val stats = providerMetaByPackage[candidate.packageName]
                WatchNextServiceSettingItem(
                    packageName = candidate.packageName,
                    appLabel = candidate.appLabel.ifBlank { stats?.appLabel ?: candidate.packageName },
                    activityName = candidate.activityName.ifBlank { stats?.activityName.orEmpty() },
                    hasTvBanner = candidate.hasTvBanner || (stats?.hasTvBanner == true),
                    isEnabled = candidate.packageName !in disabledPackages,
                    availableItemsCount = stats?.availableDisplayCount ?: 0,
                )
            }
            .sortedWith(
                compareByDescending<WatchNextServiceSettingItem> { it.availableItemsCount > 0 }
                    .thenBy { it.appLabel.lowercase(Locale.ROOT) }
                    .thenBy { it.packageName },
            )
    }

    fun formatPerServiceDiagnosticCounts(services: List<WatchNextServiceSettingItem>): String {
        if (services.isEmpty()) return ""
        return services.joinToString(" · ") { service ->
            "${service.appLabel} (${service.availableItemsCount})"
        }
    }

    fun mergeAndDeduplicate(
        watchNextItems: List<WatchNextProgramItem>,
        previewChannelItems: List<WatchNextProgramItem>,
    ): List<WatchNextProgramItem> {
        val combined = LinkedHashMap<String, WatchNextProgramItem>()

        fun addIfNew(item: WatchNextProgramItem) {
            val dedupKey = dedupKeyFor(item)
            combined.putIfAbsent(dedupKey, item)
        }

        watchNextItems
            .sortedWith(WATCH_NEXT_ITEM_COMPARATOR)
            .forEach(::addIfNew)

        previewChannelItems
            .sortedWith(PREVIEW_ITEM_COMPARATOR)
            .forEach(::addIfNew)

        return combined.values
            .sortedByDescending { it.lastEngagementMillis }
            .take(MAX_FLAT_MERGED_ITEMS)
    }

    private fun isEligiblePackage(
        packageName: String,
        disabledPackages: Set<String>,
        selfPackageName: String,
    ): Boolean {
        val clean = packageName.trim()
        if (clean.isEmpty()) return false
        if (selfPackageName.isNotBlank() && clean == selfPackageName) return false
        return clean !in disabledPackages
    }

    private fun deduplicateSorted(sortedItems: List<WatchNextProgramItem>): List<WatchNextProgramItem> {
        if (sortedItems.size <= 1) return sortedItems
        val deduped = LinkedHashMap<String, WatchNextProgramItem>(sortedItems.size)
        for (item in sortedItems) {
            deduped.putIfAbsent(dedupKeyFor(item), item)
        }
        return deduped.values.toList()
    }

    private fun dedupKeyFor(item: WatchNextProgramItem): String {
        val identity = item.intentUri?.trim()?.takeIf { it.isNotEmpty() }
            ?: item.title.trim().lowercase(Locale.ROOT)
        return "${item.packageName.lowercase(Locale.ROOT)}|$identity"
    }

    private data class ShelfBuildEntry(
        val shelf: WatchNextServiceShelf,
        val hasRealProgress: Boolean,
    )

    private val WATCH_NEXT_ITEM_COMPARATOR: Comparator<WatchNextProgramItem> =
        compareByDescending<WatchNextProgramItem> {
            it.isPriorityWatchNext || ((it.progressFraction ?: 0f) > 0f)
        }
            .thenByDescending { it.lastEngagementMillis }
            .thenByDescending { it.progressFraction ?: -1f }

    private val PREVIEW_ITEM_COMPARATOR: Comparator<WatchNextProgramItem> =
        compareByDescending<WatchNextProgramItem> { it.isFromContinueChannel }
            .thenByDescending { (it.progressFraction ?: 0f) > 0f }
            .thenByDescending { it.lastEngagementMillis }
            .thenByDescending { it.progressFraction ?: -1f }

    private val SHELF_ORDER_COMPARATOR: Comparator<ShelfBuildEntry> =
        compareByDescending<ShelfBuildEntry> { it.shelf.latestEngagementMillis > 0L }
            .thenByDescending { it.shelf.latestEngagementMillis }
            .thenByDescending { it.shelf.hasWatchNextItems }
            .thenByDescending { it.hasRealProgress }
            .thenBy { it.shelf.appLabel.lowercase(Locale.ROOT) }
            .thenBy { it.shelf.packageName }
}
