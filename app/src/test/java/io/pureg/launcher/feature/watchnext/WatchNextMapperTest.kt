package io.pureg.launcher.feature.watchnext

import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchNextMapperTest {

    @Test
    fun `reconhece plataformas da Play Store e Stremio Nuvio incluindo forks para organizacao de apps`() {
        assertTrue(WatchNextMapper.isKnownStreamingPackage("com.netflix.ninja"))
        assertTrue(WatchNextMapper.isKnownStreamingPackage("com.amazon.amazonvideo.livingroom"))
        assertTrue(WatchNextMapper.isKnownStreamingPackage("com.wbd.stream"))
        assertTrue(WatchNextMapper.isKnownStreamingPackage("com.disney.disneyplus"))
        assertTrue(WatchNextMapper.isKnownStreamingPackage("com.apple.atve.androidtv.appletv"))
        assertTrue(WatchNextMapper.isKnownStreamingPackage("com.stremio.one"))
        assertTrue(WatchNextMapper.isKnownStreamingPackage("io.nuvio.tv.fork"))
        assertFalse(WatchNextMapper.isKnownStreamingPackage("com.android.settings"))
    }

    @Test
    fun `computeProgressFraction calcula fracao limitada e ignora valores invalidos`() {
        assertNull(WatchNextMapper.computeProgressFraction(0L, 1000L))
        assertNull(WatchNextMapper.computeProgressFraction(500L, 0L))
        val half = WatchNextMapper.computeProgressFraction(1500L, 3000L)
        assertNotNull(half)
        assertEquals(0.5f, half!!, 0.001f)
    }

    @Test
    fun `buildServiceShelves agrupa por servico sem monopolio e limita cada fila`() {
        val stremioItems = (1..25).map { idx ->
            sampleItem(
                id = "stremio_$idx",
                packageName = "com.stremio.one",
                appLabel = "Stremio",
                title = "Filme Stremio $idx",
                lastEngagementMillis = 1_000L + idx,
                origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
                isPriorityWatchNext = true,
            )
        }
        val primeItems = listOf(
            sampleItem(
                id = "prime_1",
                packageName = "com.amazon.amazonvideo.livingroom",
                appLabel = "Prime Video",
                title = "Série Prime",
                lastEngagementMillis = 500L,
                origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
                isPriorityWatchNext = true,
            ),
        )
        val futureBrandItems = listOf(
            sampleItem(
                id = "future_1",
                packageName = "com.example.futurostreaming",
                appLabel = "FuturoTV",
                title = "Documentário",
                lastEngagementMillis = 5_000L,
                origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
                isPriorityWatchNext = true,
            ),
        )

        val shelves = WatchNextMapper.buildServiceShelves(
            watchNextItems = stremioItems + primeItems + futureBrandItems,
            previewChannelItems = emptyList(),
            includePreviewFallback = true,
        )

        assertEquals(3, shelves.size)
        // Ordem pela atividade mais recente: FuturoTV (5000) -> Stremio (1025) -> Prime Video (500)
        assertEquals("com.example.futurostreaming", shelves[0].packageName)
        assertEquals("com.stremio.one", shelves[1].packageName)
        assertEquals("com.amazon.amazonvideo.livingroom", shelves[2].packageName)

        // Nenhum serviço monopoliza os restantes e cada fila respeita o limite de RAM
        assertEquals(WatchNextMapper.MAX_ITEMS_PER_SERVICE_WATCH_NEXT, shelves[1].items.size)
        assertEquals("stremio_25", shelves[1].items.first().id)
        assertEquals(1, shelves[0].items.size)
        assertEquals(1, shelves[2].items.size)
    }

    @Test
    fun `buildServiceShelves mantem registos com last_engagement_time zero e prioriza progresso real`() {
        val items = listOf(
            sampleItem(
                id = "prime_no_progress",
                packageName = "com.amazon.amazonvideo.livingroom",
                appLabel = "Prime Video",
                title = "Sugestão Prime",
                progressFraction = null,
                lastEngagementMillis = 0L,
                origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
                isPriorityWatchNext = false,
            ),
            sampleItem(
                id = "prime_with_progress",
                packageName = "com.amazon.amazonvideo.livingroom",
                appLabel = "Prime Video",
                title = "Série em Curso",
                progressFraction = 0.42f,
                lastEngagementMillis = 0L,
                origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
                isPriorityWatchNext = true,
            ),
        )

        val shelves = WatchNextMapper.buildServiceShelves(
            watchNextItems = items,
            previewChannelItems = emptyList(),
            includePreviewFallback = true,
        )

        assertEquals(1, shelves.size)
        assertEquals(2, shelves[0].items.size)
        assertEquals("prime_with_progress", shelves[0].items[0].id)
        assertEquals("prime_no_progress", shelves[0].items[1].id)
    }

    @Test
    fun `fallback preview_program preenche ate 12 itens apenas quando watch_next tem zero registos`() {
        val watchNext = listOf(
            sampleItem(
                id = "prime_wn",
                packageName = "com.amazon.amazonvideo.livingroom",
                appLabel = "Prime Video",
                title = "Prime Watch Next",
                lastEngagementMillis = 2_000L,
                origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
                isPriorityWatchNext = true,
            ),
        )
        val primePreviewShouldIgnore = listOf(
            sampleItem(
                id = "prime_prev",
                packageName = "com.amazon.amazonvideo.livingroom",
                appLabel = "Prime Video",
                title = "Canal Promo Prime",
                lastEngagementMillis = 9_999L,
                origin = WatchNextOrigin.PREVIEW_CHANNEL,
                isFromContinueChannel = false,
            ),
        )
        val nuvioPromoPreview = (1..8).map { idx ->
            sampleItem(
                id = "nuvio_promo_$idx",
                packageName = "com.nuvio.tv",
                appLabel = "Nuvio",
                title = "Catálogo $idx",
                posterUri = null, // poster_art_uri nulo deve continuar válido
                lastEngagementMillis = 0L,
                origin = WatchNextOrigin.PREVIEW_CHANNEL,
                isFromContinueChannel = false,
            )
        }
        val nuvioContinuePreview = (1..8).map { idx ->
            sampleItem(
                id = "nuvio_cont_$idx",
                packageName = "com.nuvio.tv",
                appLabel = "Nuvio",
                title = "Em Curso $idx",
                posterUri = null,
                lastEngagementMillis = 0L,
                origin = WatchNextOrigin.PREVIEW_CHANNEL,
                isFromContinueChannel = true,
            )
        }

        val shelves = WatchNextMapper.buildServiceShelves(
            watchNextItems = watchNext,
            previewChannelItems = primePreviewShouldIgnore + nuvioPromoPreview + nuvioContinuePreview,
            includePreviewFallback = true,
        )

        assertEquals(2, shelves.size)
        // Prime tem watch_next real (2000ms) -> 1º lugar e ignora o seu canal preview
        assertEquals("com.amazon.amazonvideo.livingroom", shelves[0].packageName)
        assertEquals(listOf("prime_wn"), shelves[0].items.map { it.id })

        // Nuvio usa fallback de preview_program limitado a 12 itens, priorizando canais "Continue / My Stuff"
        val nuvioShelf = shelves[1]
        assertEquals("com.nuvio.tv", nuvioShelf.packageName)
        assertEquals(WatchNextMapper.MAX_ITEMS_PER_SERVICE_PREVIEW_FALLBACK, nuvioShelf.items.size)
        assertTrue(nuvioShelf.items.take(8).all { it.isFromContinueChannel })
        assertNull(nuvioShelf.items.first().posterUri)

        // Quando o fallback de canais está desligado nas Definições, só mostra Prime
        val withoutPreviewFallback = WatchNextMapper.buildServiceShelves(
            watchNextItems = watchNext,
            previewChannelItems = nuvioContinuePreview,
            includePreviewFallback = false,
        )
        assertEquals(listOf("com.amazon.amazonvideo.livingroom"), withoutPreviewFallback.map { it.packageName })
    }

    @Test
    fun `ordenacao das filas prioriza atividade mais recente antes de timestamp zero e fallback`() {
        val watchNextOld = sampleItem(
            id = "old",
            packageName = "app.old",
            appLabel = "OldApp",
            title = "Filme Antigo",
            lastEngagementMillis = 1_000L,
            origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
        )
        val watchNextRecent = sampleItem(
            id = "recent",
            packageName = "app.recent",
            appLabel = "RecentApp",
            title = "Série Recente",
            lastEngagementMillis = 9_000L,
            origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
        )
        val watchNextZeroTimestamp = sampleItem(
            id = "zero",
            packageName = "app.zero",
            appLabel = "ZeroApp",
            title = "Prime Item",
            progressFraction = 0.5f,
            lastEngagementMillis = 0L,
            origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
            isPriorityWatchNext = true,
        )
        val previewOnly = sampleItem(
            id = "preview",
            packageName = "app.preview",
            appLabel = "PreviewApp",
            title = "Sugestão",
            lastEngagementMillis = 0L,
            origin = WatchNextOrigin.PREVIEW_CHANNEL,
            isFromContinueChannel = true,
        )

        val shelves = WatchNextMapper.buildServiceShelves(
            watchNextItems = listOf(watchNextZeroTimestamp, watchNextOld, watchNextRecent),
            previewChannelItems = listOf(previewOnly),
            includePreviewFallback = true,
        )

        assertEquals(
            listOf("app.recent", "app.old", "app.zero", "app.preview"),
            shelves.map { it.packageName },
        )
    }

    @Test
    fun `persistencia e descoberta dinamica ativam novos servicos por defeito e ocultam desativados`() {
        val initialPrefs = LauncherPreferences()
        assertTrue(initialPrefs.disabledWatchNextPackages.isEmpty())
        assertTrue(initialPrefs.watchNextIncludeAppChannels)
        assertFalse(initialPrefs.showWatchNextDiagnostics)

        // Simular DataStore setWatchNextPackageEnabled
        val afterDisable = LauncherPreferencesRepository.updateDisabledPackagesSet(
            current = initialPrefs.disabledWatchNextPackages,
            packageName = "com.stremio.one",
            enabled = false,
        )
        assertEquals(setOf("com.stremio.one"), afterDisable)

        val installed = listOf(
            WatchNextServiceCandidate(
                packageName = "com.stremio.one",
                appLabel = "Stremio",
                requestsWriteEpgData = true,
            ),
            WatchNextServiceCandidate(
                packageName = "com.future.streaming",
                appLabel = "Future Stream",
                isVideoCategory = true,
            ),
            WatchNextServiceCandidate(
                packageName = "com.unknown.calculator",
                appLabel = "Calculator",
                requestsWriteEpgData = false,
                isVideoCategory = false,
            ),
        )
        val providerStats = mapOf(
            "com.stremio.one" to WatchNextPackageStats(
                packageName = "com.stremio.one",
                appLabel = "Stremio",
                watchNextCount = 58,
            ),
            "com.brandnew.provider" to WatchNextPackageStats(
                packageName = "com.brandnew.provider",
                appLabel = "New Provider",
                previewCount = 7,
            ),
        )

        val detected = WatchNextMapper.buildDetectedServices(
            installedCandidates = installed,
            providerMetaByPackage = providerStats,
            disabledPackages = afterDisable,
            selfPackageName = "io.pureg.launcher",
        )

        // Calculadora ignorada; Stremio, Future Stream (CATEGORY_VIDEO) e New Provider (TvProvider) incluídos
        val byPkg = detected.associateBy { it.packageName }
        assertNull(byPkg["com.unknown.calculator"])
        assertFalse(byPkg.getValue("com.stremio.one").isEnabled)
        assertEquals(58, byPkg.getValue("com.stremio.one").availableItemsCount)

        // Novo serviço futuro instalado fica ativo por defeito automaticamente!
        assertTrue(byPkg.getValue("com.future.streaming").isEnabled)
        assertEquals(0, byPkg.getValue("com.future.streaming").availableItemsCount)
        assertTrue(byPkg.getValue("com.brandnew.provider").isEnabled)
        assertEquals(7, byPkg.getValue("com.brandnew.provider").availableItemsCount)

        // Serviço desativado não gera fila na página Continuar a Ver
        val shelves = WatchNextMapper.buildServiceShelves(
            watchNextItems = listOf(
                sampleItem("st1", "com.stremio.one", "Stremio", "Show 1", 900L, WatchNextOrigin.WATCH_NEXT_PROVIDER),
            ),
            previewChannelItems = listOf(
                sampleItem("np1", "com.brandnew.provider", "New Provider", "Film 1", 0L, WatchNextOrigin.PREVIEW_CHANNEL),
            ),
            includePreviewFallback = true,
            disabledPackages = afterDisable,
        )
        assertEquals(listOf("com.brandnew.provider"), shelves.map { it.packageName })

        // Reativar remove o pacote do conjunto desativado
        val afterReenable = LauncherPreferencesRepository.updateDisabledPackagesSet(
            current = afterDisable,
            packageName = "com.stremio.one",
            enabled = true,
        )
        assertTrue(afterReenable.isEmpty())
    }

    @Test
    fun `isContinueWatchingChannelName reconhece nomes multilingues incluindo Watch Next e My Stuff`() {
        assertTrue(WatchNextMapper.isContinueWatchingChannelName("Continue Watching"))
        assertTrue(WatchNextMapper.isContinueWatchingChannelName("Continuar a ver"))
        assertTrue(WatchNextMapper.isContinueWatchingChannelName("Continuar assistindo"))
        assertTrue(WatchNextMapper.isContinueWatchingChannelName("Seguir viendo"))
        assertTrue(WatchNextMapper.isContinueWatchingChannelName("Watch Next"))
        assertTrue(WatchNextMapper.isContinueWatchingChannelName("My Stuff"))
        assertTrue(WatchNextMapper.isContinueWatchingChannelName("Os meus programas"))
        assertFalse(WatchNextMapper.isContinueWatchingChannelName("Recommended Movies"))
        assertFalse(WatchNextMapper.isContinueWatchingChannelName(null))
    }

    @Test
    fun `chooseArtworkUri prefere thumbnail panoramico e valida esquemas seguros`() {
        assertEquals(
            "https://example.com/thumb.jpg",
            WatchNextMapper.chooseArtworkUri(
                posterArtUri = "https://example.com/poster.jpg",
                thumbnailUri = "https://example.com/thumb.jpg",
            ),
        )
        assertEquals(
            "content://tv/poster/1",
            WatchNextMapper.chooseArtworkUri(
                posterArtUri = "content://tv/poster/1",
                thumbnailUri = "file:///local/bad.png",
            ),
        )
        assertNull(
            WatchNextMapper.chooseArtworkUri(
                posterArtUri = "file:///tmp/x.jpg",
                thumbnailUri = "javascript:alert(1)",
            ),
        )
    }

    @Test
    fun `isWatchlistWithoutProgress ignora apenas watchlist sem reproducao`() {
        assertTrue(WatchNextMapper.isWatchlistWithoutProgress(WatchNextMapper.WATCH_NEXT_TYPE_WATCHLIST, 0L))
        assertFalse(WatchNextMapper.isWatchlistWithoutProgress(WatchNextMapper.WATCH_NEXT_TYPE_WATCHLIST, 45_000L))
        assertFalse(WatchNextMapper.isWatchlistWithoutProgress(0, 0L))
    }

    @Test
    fun `formatPerServiceDiagnosticCounts gera contagem detalhada por servico`() {
        val services = listOf(
            WatchNextServiceSettingItem("com.stremio.one", "Stremio", isEnabled = true, availableItemsCount = 58),
            WatchNextServiceSettingItem("com.amazon.amazonvideo.livingroom", "Prime Video", isEnabled = true, availableItemsCount = 5),
            WatchNextServiceSettingItem("com.nuvio.tv", "Nuvio", isEnabled = true, availableItemsCount = 0),
        )
        assertEquals(
            "Stremio (58) · Prime Video (5) · Nuvio (0)",
            WatchNextMapper.formatPerServiceDiagnosticCounts(services),
        )
    }

    @Test
    fun `WatchNextUiData inicia sem permissao e com origem NONE`() {
        val initial = WatchNextUiData()
        assertFalse(initial.hasListingPermission)
        assertFalse(initial.needsPermissionPrompt)
        assertEquals(WatchNextPermissionSource.NONE, initial.permissionSource)
        assertEquals(
            setOf(
                WatchNextPermissionSource.NONE,
                WatchNextPermissionSource.SYSTEM,
                WatchNextPermissionSource.ADB,
            ),
            WatchNextPermissionSource.entries.toSet(),
        )
    }

    private fun sampleItem(
        id: String,
        packageName: String,
        appLabel: String,
        title: String,
        lastEngagementMillis: Long,
        origin: WatchNextOrigin,
        posterUri: String? = "https://example.com/$id.jpg",
        progressFraction: Float? = null,
        isPriorityWatchNext: Boolean = false,
        isFromContinueChannel: Boolean = false,
    ): WatchNextProgramItem {
        return WatchNextProgramItem(
            id = id,
            packageName = packageName,
            appLabel = appLabel,
            title = title,
            episodeTitle = null,
            seasonNumber = null,
            episodeNumber = null,
            posterUri = posterUri,
            intentUri = "example://$id",
            progressFraction = progressFraction,
            lastEngagementMillis = lastEngagementMillis,
            origin = origin,
            isPriorityWatchNext = isPriorityWatchNext,
            isFromContinueChannel = isFromContinueChannel,
        )
    }
}
