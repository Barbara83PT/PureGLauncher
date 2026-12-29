package io.pureg.launcher.feature.watchnext

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.database.ContentObserver
import android.database.Cursor
import android.database.sqlite.SQLiteException
import android.media.tv.TvContract
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.BaseColumns
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PermissionInfoCompat
import androidx.tvprovider.media.tv.TvContractCompat
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.coroutines.PureGCoroutineHandlers
import io.pureg.launcher.core.coroutines.runSuspendCatching
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.feature.debloat.DebloatFeatureProvider
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Motor dinâmico de "Continuar a Ver":
 * - Consulta `watch_next_program`, `preview_program` e `channels` sem whitelists fechadas de marcas;
 * - Preserva entradas com `last_engagement_time_utc_millis == 0` ou `null`;
 * - Mantém fallback ADB no flavor `debloat`;
 * - Escreve resumo real por pacote em Logcat (`PureGWatchNext`).
 */
class WatchNextRepository(
    context: Context,
    private val preferencesRepository: LauncherPreferencesRepository? = null,
    private val debloatFeatureProvider: DebloatFeatureProvider? = null,
    private val autoRefreshOnInit: Boolean = true,
    exceptionHandler: CoroutineExceptionHandler = PureGCoroutineHandlers.defaultHandler("WatchNext"),
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    private val _data = MutableStateFlow(WatchNextUiData(isLoading = true))
    val data: StateFlow<WatchNextUiData> = _data.asStateFlow()

    @Volatile
    private var refreshJob: Job? = null

    @Volatile
    private var lastAdbFailureAtMillis: Long = 0L

    private val contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            scheduleDebouncedRefresh()
        }
    }

    init {
        registerContentObservers()
        observePreferenceChanges()
        if (autoRefreshOnInit) {
            refresh()
        }
    }

    @Volatile
    private var isClosed = false

    /**
     * Fecha o motor de forma limpa e idempotente: desregistra o observer, cancela o
     * scope e qualquer refresh pendente. Seguro chamar mais de uma vez; o singleton da
     * app normalmente nunca o chama (vida útil = processo).
     */
    fun close() {
        if (isClosed) return
        isClosed = true
        runCatching { appContext.contentResolver.unregisterContentObserver(contentObserver) }
        observersRegistered = false
        refreshJob?.cancel()
        refreshJob = null
        scope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    }

    private fun observePreferenceChanges() {
        val repo = preferencesRepository ?: return
        scope.launch {
            repo.preferences
                .map { it.watchNextIncludeAppChannels }
                .distinctUntilChanged()
                .drop(1)
                .collect { refresh() }
        }
    }

    fun hasReadTvListingsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            READ_TV_LISTINGS_PERMISSION,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refresh(forceAdbRetry: Boolean = false) {
        if (forceAdbRetry) {
            lastAdbFailureAtMillis = 0L
        }
        refreshJob?.cancel()
        refreshJob = scope.launch {
            _data.update { it.copy(isLoading = true) }
            val result = withContext(Dispatchers.IO) { queryPrograms(forceAdbRetry = forceAdbRetry) }
            _data.value = result
        }
    }

    fun refreshIfStale(minIntervalMs: Long = NAVIGATION_REFRESH_MIN_INTERVAL_MS) {
        val current = _data.value
        if (current.isLoading) return
        val elapsed = System.currentTimeMillis() - current.lastUpdatedAtMillis
        if (current.lastUpdatedAtMillis <= 0L || elapsed >= minIntervalMs) {
            refresh(forceAdbRetry = false)
        }
    }

    private fun scheduleDebouncedRefresh() {
        refreshJob?.cancel()
        refreshJob = scope.launch {
            delay(OBSERVER_DEBOUNCE_MS)
            _data.update { it.copy(isLoading = true) }
            val result = withContext(Dispatchers.IO) { queryPrograms(forceAdbRetry = false) }
            _data.value = result
        }
    }

    fun openProgram(context: Context, item: WatchNextProgramItem): Boolean {
        val rawUri = item.intentUri?.trim()?.takeIf { it.isNotEmpty() }
        if (rawUri != null) {
            val baseIntent = buildSafeDeepLinkIntent(
                rawUri = rawUri,
                expectedPackage = item.packageName,
                ownPackageName = context.packageName,
            )
            if (baseIntent != null) {
                val pinnedIntent = if (item.packageName.isNotBlank() &&
                    baseIntent.component == null &&
                    baseIntent.`package`.isNullOrBlank()
                ) {
                    Intent(baseIntent).apply { `package` = item.packageName }
                } else {
                    baseIntent
                }
                if (tryStartActivity(context, pinnedIntent)) return true
                if (pinnedIntent !== baseIntent && tryStartActivity(context, baseIntent)) return true
            }
        }

        if (item.packageName.isNotBlank()) {
            val pm = context.packageManager
            val fallbackIntent = pm.getLeanbackLaunchIntentForPackage(item.packageName)
                ?: pm.getLaunchIntentForPackage(item.packageName)
            if (fallbackIntent != null) {
                return tryStartActivity(context, fallbackIntent)
            }
        }
        return false
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    @Volatile
    private var observersRegistered = false

    private fun registerContentObservers() {
        // Guarda de registo único: init tardio/re-criações nunca duplicam observers.
        if (observersRegistered || isClosed) return
        val resolver = appContext.contentResolver
        var anyRegistered = false
        listOf(
            TvContractCompat.WatchNextPrograms.CONTENT_URI,
            TvContractCompat.Channels.CONTENT_URI,
            TvContractCompat.PreviewPrograms.CONTENT_URI,
        ).forEach { uri ->
            val ok = runCatching {
                resolver.registerContentObserver(uri, true, contentObserver)
            }.isSuccess
            if (ok) {
                anyRegistered = true
            }
        }
        if (anyRegistered) {
            observersRegistered = true
        }
    }

    private suspend fun queryPrograms(forceAdbRetry: Boolean = false): WatchNextUiData {
        val resolver: ContentResolver = appContext.contentResolver
        var accessRestricted = false
        var hasListingPerm = hasReadTvListingsPermission()
        val includeAppChannels = runSuspendCatching {
            preferencesRepository?.preferences?.first()?.watchNextIncludeAppChannels
        }.getOrNull() ?: true

        val nowMillis = System.currentTimeMillis()
        val adbCooldownActive = !forceAdbRetry &&
            lastAdbFailureAtMillis > 0L &&
            (nowMillis - lastAdbFailureAtMillis) < ADB_FAILURE_COOLDOWN_MS

        // Quando a ponte opcional CleanYourTV está disponível, tenta conceder READ_TV_LISTINGS antes de consultar ContentResolver
        val provider = debloatFeatureProvider
        if (!hasListingPerm && provider != null && !adbCooldownActive) {
            val grantedViaAdb = runSuspendCatching { provider.tryGrantReadTvListingsViaAdb() }.getOrDefault(false)
            if (grantedViaAdb) {
                LauncherPreferencesRepository.setWatchNextGrantedViaAdb(appContext, true)
                hasListingPerm = hasReadTvListingsPermission()
                lastAdbFailureAtMillis = 0L
            } else {
                lastAdbFailureAtMillis = System.currentTimeMillis()
            }
        }

        val installedCache = HashMap<String, InstalledPackageMeta?>()
        val rawWnCounts = LinkedHashMap<String, Int>()
        val rawPrevCounts = LinkedHashMap<String, Int>()
        val rawChCounts = LinkedHashMap<String, Int>()

        // 1. Consulta oficial WatchNextPrograms (todos os pacotes, sem whitelists)
        val watchNextResult = runSuspendCatching {
            queryProgramUri(
                resolver = resolver,
                uri = TvContractCompat.WatchNextPrograms.CONTENT_URI,
                origin = WatchNextOrigin.WATCH_NEXT_PROVIDER,
                primaryProjection = WATCH_NEXT_PROJECTION,
                fallbackProjection = WATCH_NEXT_MINIMAL_PROJECTION,
                rawCountsCollector = rawWnCounts,
                installedCache = installedCache,
                channelMap = emptyMap(),
            )
        }
        val wnException = watchNextResult.exceptionOrNull()
        if (wnException is SecurityException) {
            accessRestricted = true
        }
        val directWatchNextItems = watchNextResult.getOrDefault(emptyList())

        // 2. Consulta Channels + PreviewPrograms para descoberta automática e fallback
        val channels = runSuspendCatching {
            queryPreviewChannels(
                resolver = resolver,
                rawChannelCounts = rawChCounts,
                installedCache = installedCache,
            )
        }.getOrDefault(emptyList())
        val channelMap = channels.associateBy { it.channelId }

        val previewResult = runSuspendCatching {
            queryProgramUri(
                resolver = resolver,
                uri = TvContractCompat.PreviewPrograms.CONTENT_URI,
                origin = WatchNextOrigin.PREVIEW_CHANNEL,
                primaryProjection = PREVIEW_PROGRAM_PROJECTION,
                fallbackProjection = PREVIEW_PROGRAM_MINIMAL_PROJECTION,
                rawCountsCollector = rawPrevCounts,
                installedCache = installedCache,
                channelMap = channelMap,
            )
        }
        if (previewResult.exceptionOrNull() is SecurityException && directWatchNextItems.isEmpty()) {
            accessRestricted = true
        }

        val directPreviewItems = if (previewResult.isSuccess && (previewResult.getOrNull()?.isNotEmpty() == true || channels.isEmpty())) {
            previewResult.getOrDefault(emptyList())
        } else {
            queryPreviewProgramsPerChannel(
                resolver = resolver,
                channels = channels,
                rawCountsCollector = rawPrevCounts,
                installedCache = installedCache,
                channelMap = channelMap,
            )
        }

        var finalWatchNextItems = directWatchNextItems
        var finalPreviewItems = if (includeAppChannels) directPreviewItems else emptyList()
        var finalWnCounts: Map<String, Int> = rawWnCounts
        var finalPrevCounts: Map<String, Int> = rawPrevCounts
        var finalChCounts: Map<String, Int> = rawChCounts
        var adbFallbackUsed = false

        val permDiag = if (hasListingPerm) {
            appContext.getString(R.string.watch_next_diag_permission_ok)
        } else {
            appContext.getString(R.string.watch_next_diag_permission_missing)
        }

        val directDiagnostic = when {
            wnException is SecurityException && directWatchNextItems.isEmpty() && finalPreviewItems.isEmpty() ->
                "$permDiag · ${appContext.getString(R.string.watch_next_diag_content_resolver_restricted)}"
            directWatchNextItems.isEmpty() && finalPreviewItems.isEmpty() ->
                "$permDiag · ${appContext.getString(R.string.watch_next_diag_content_resolver_empty)}"
            else ->
                "$permDiag · ${
                    appContext.getString(
                        R.string.watch_next_diag_content_resolver_ok,
                        directWatchNextItems.size + finalPreviewItems.size,
                        directWatchNextItems.size,
                        finalPreviewItems.size,
                    )
                }"
        }

        var diagnosticSummary = directDiagnostic

        // 3. Fallback opcional via ponte CleanYourTV quando ContentResolver não obteve resultados
        val allowFallbackAdb = forceAdbRetry ||
            lastAdbFailureAtMillis <= 0L ||
            (System.currentTimeMillis() - lastAdbFailureAtMillis) >= ADB_FAILURE_COOLDOWN_MS
        if (directWatchNextItems.isEmpty() && directPreviewItems.isEmpty() && provider != null && allowFallbackAdb) {
            val adbResult = runSuspendCatching {
                provider.queryWatchNextAdbFallback(includeAppChannels = includeAppChannels)
            }.getOrNull()

            if (adbResult != null) {
                val hasAdbData = adbResult.watchNextItems.isNotEmpty() ||
                    adbResult.previewItems.isNotEmpty() ||
                    adbResult.watchNextCountsByPackage.isNotEmpty() ||
                    adbResult.previewCountsByPackage.isNotEmpty()
                if (WatchNextAdbCooldownPolicy.shouldClearCooldown(adbResult.adbStatus)) {
                    lastAdbFailureAtMillis = 0L
                } else if (WatchNextAdbCooldownPolicy.shouldStartCooldown(
                        adbStatus = adbResult.adbStatus,
                        hasAdbData = hasAdbData,
                    )
                ) {
                    lastAdbFailureAtMillis = System.currentTimeMillis()
                }
                if (hasAdbData) {
                    finalWatchNextItems = filterInstalledItems(adbResult.watchNextItems, installedCache)
                    finalPreviewItems = if (includeAppChannels) {
                        filterInstalledItems(adbResult.previewItems, installedCache)
                    } else {
                        emptyList()
                    }
                    finalWnCounts = adbResult.watchNextCountsByPackage
                    finalPrevCounts = adbResult.previewCountsByPackage
                    finalChCounts = adbResult.channelCountsByPackage
                    accessRestricted = false
                    adbFallbackUsed = adbResult.watchNextItems.isNotEmpty() || adbResult.previewItems.isNotEmpty()
                }
                diagnosticSummary = "$directDiagnostic | ${adbResult.diagnosticSummary}"
                hasListingPerm = hasReadTvListingsPermission()
            } else {
                lastAdbFailureAtMillis = System.currentTimeMillis()
            }
        }

        if (!hasListingPerm) {
            LauncherPreferencesRepository.setWatchNextGrantedViaAdb(appContext, false)
        }

        val permissionSource = when {
            hasListingPerm && LauncherPreferencesRepository.isWatchNextGrantedViaAdb(appContext) ->
                WatchNextPermissionSource.ADB
            hasListingPerm ->
                WatchNextPermissionSource.SYSTEM
            adbFallbackUsed ->
                WatchNextPermissionSource.ADB
            else ->
                WatchNextPermissionSource.NONE
        }

        val providerServiceMeta = buildProviderServiceMeta(
            wnCounts = finalWnCounts,
            prevCounts = finalPrevCounts,
            chCounts = finalChCounts,
            installedCache = installedCache,
        )

        if (BuildConfig.DEBUG) {
            Log.d(
                TAG,
                "watch_next=$finalWnCounts, preview=$finalPrevCounts, channels=$finalChCounts",
            )
        }

        val mergedFlat = WatchNextMapper.mergeAndDeduplicate(
            watchNextItems = finalWatchNextItems,
            previewChannelItems = finalPreviewItems,
        )
        val hasAnySourceRows = finalWatchNextItems.isNotEmpty() || finalPreviewItems.isNotEmpty()
        val runtimeRequestable = isReadTvListingsRuntimeRequestable(appContext)
        val canGrantViaAdb = debloatFeatureProvider != null
        val oemRestricted = !hasListingPerm && (accessRestricted || !runtimeRequestable)
        val effectiveAccessRestricted = oemRestricted && !hasAnySourceRows && (!canGrantViaAdb || accessRestricted)
        val effectiveNeedsPrompt = !hasListingPerm && !hasAnySourceRows &&
            (runtimeRequestable || (canGrantViaAdb && !accessRestricted))

        return WatchNextUiData(
            items = mergedFlat,
            watchNextItems = finalWatchNextItems,
            previewItems = finalPreviewItems,
            rawWatchNextCounts = finalWnCounts,
            rawPreviewCounts = finalPrevCounts,
            rawChannelCounts = finalChCounts,
            providerServiceMeta = providerServiceMeta,
            isLoading = false,
            accessRestricted = effectiveAccessRestricted,
            hasListingPermission = hasListingPerm,
            needsPermissionPrompt = effectiveNeedsPrompt,
            canRequestRuntimePermission = runtimeRequestable,
            isOemPermissionRestricted = oemRestricted,
            permissionSource = permissionSource,
            diagnosticSummary = diagnosticSummary,
            lastUpdatedAtMillis = System.currentTimeMillis(),
        )
    }

    private fun queryPreviewChannels(
        resolver: ContentResolver,
        rawChannelCounts: MutableMap<String, Int>,
        installedCache: MutableMap<String, InstalledPackageMeta?>,
    ): List<PreviewChannelMeta> {
        val cursor: Cursor = queryCursorWithFallback(
            resolver = resolver,
            uri = TvContractCompat.Channels.CONTENT_URI,
            primaryProjection = CHANNELS_PROJECTION,
            fallbackProjection = null,
        ) ?: return emptyList()

        val channels = ArrayList<PreviewChannelMeta>()
        val selfPkg = appContext.packageName
        cursor.use { c ->
            val idIdx = c.getColumnIndex(BaseColumns._ID)
            val nameIdx = c.getColumnIndex(TvContractCompat.Channels.COLUMN_DISPLAY_NAME)
            val pkgIdx = c.getColumnIndex(TvContractCompat.Channels.COLUMN_PACKAGE_NAME)
            val typeIdx = c.getColumnIndex(TvContractCompat.Channels.COLUMN_TYPE)

            while (c.moveToNext()) {
                if (idIdx < 0 || c.isNull(idIdx)) continue
                val pkg = c.safeString(pkgIdx)?.trim().orEmpty()
                if (pkg.isEmpty() || pkg == selfPkg) continue
                if (resolveInstalledMeta(pkg, installedCache) == null) continue

                rawChannelCounts[pkg] = (rawChannelCounts[pkg] ?: 0) + 1

                val type = c.safeString(typeIdx)?.trim().orEmpty()
                val isPreviewType = type.isEmpty() || type == TvContractCompat.Channels.TYPE_PREVIEW
                if (!isPreviewType) continue

                val displayName = c.safeString(nameIdx)?.trim().orEmpty()
                channels.add(
                    PreviewChannelMeta(
                        channelId = c.getLong(idIdx),
                        packageName = pkg,
                        displayName = displayName,
                        isContinueName = WatchNextMapper.isContinueWatchingChannelName(displayName),
                    ),
                )
            }
        }
        return channels.sortedByDescending { it.isContinueName }
    }

    private fun queryPreviewProgramsPerChannel(
        resolver: ContentResolver,
        channels: List<PreviewChannelMeta>,
        rawCountsCollector: MutableMap<String, Int>,
        installedCache: MutableMap<String, InstalledPackageMeta?>,
        channelMap: Map<Long, PreviewChannelMeta>,
    ): List<WatchNextProgramItem> {
        if (channels.isEmpty()) return emptyList()
        val allRows = ArrayList<WatchNextProgramItem>()
        for (channel in channels) {
            val channelUri = TvContractCompat.buildPreviewProgramsUriForChannel(channel.channelId)
            val rows = runCatching {
                queryProgramUri(
                    resolver = resolver,
                    uri = channelUri,
                    origin = WatchNextOrigin.PREVIEW_CHANNEL,
                    primaryProjection = PREVIEW_PROGRAM_PROJECTION,
                    fallbackProjection = PREVIEW_PROGRAM_MINIMAL_PROJECTION,
                    rawCountsCollector = rawCountsCollector,
                    installedCache = installedCache,
                    channelMap = channelMap,
                    fallbackChannel = channel,
                )
            }.getOrDefault(emptyList())
            allRows.addAll(rows)
        }
        return allRows
    }

    private fun queryProgramUri(
        resolver: ContentResolver,
        uri: Uri,
        origin: WatchNextOrigin,
        primaryProjection: Array<String>,
        fallbackProjection: Array<String>?,
        rawCountsCollector: MutableMap<String, Int>,
        installedCache: MutableMap<String, InstalledPackageMeta?>,
        channelMap: Map<Long, PreviewChannelMeta>,
        fallbackChannel: PreviewChannelMeta? = null,
    ): List<WatchNextProgramItem> {
        val cursor: Cursor = queryCursorWithFallback(
            resolver = resolver,
            uri = uri,
            primaryProjection = primaryProjection,
            fallbackProjection = fallbackProjection,
        ) ?: return emptyList()

        val items = ArrayList<WatchNextProgramItem>()
        val selfPkg = appContext.packageName
        cursor.use { c ->
            val idIdx = c.getColumnIndex(BaseColumns._ID)
            val pkgIdx = c.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_PACKAGE_NAME)
            val channelIdIdx = c.getColumnIndex(TvContractCompat.PreviewPrograms.COLUMN_CHANNEL_ID)
            val titleIdx = c.getColumnIndex(TvContract.Programs.COLUMN_TITLE)
            val episodeTitleIdx = c.getColumnIndex(TvContract.Programs.COLUMN_EPISODE_TITLE)
            val seasonIdx = c.getColumnIndex(TvContract.Programs.COLUMN_SEASON_DISPLAY_NUMBER)
            val episodeIdx = c.getColumnIndex(TvContract.Programs.COLUMN_EPISODE_DISPLAY_NUMBER)
            val posterIdx = c.getColumnIndex(TvContract.Programs.COLUMN_POSTER_ART_URI)
            val thumbIdx = c.getColumnIndex(TvContract.Programs.COLUMN_THUMBNAIL_URI)
            val intentIdx = c.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_INTENT_URI)
            val durationIdx = c.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_DURATION_MILLIS)
            val posIdx = c.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS)
            val engagementIdx = c.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS)
            val watchNextTypeIdx = c.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE)
            val browsableIdx = c.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_BROWSABLE)

            while (c.moveToNext()) {
                val channelMeta = if (channelIdIdx >= 0 && !c.isNull(channelIdIdx)) {
                    channelMap[c.getLong(channelIdIdx)] ?: fallbackChannel
                } else {
                    fallbackChannel
                }

                val packageName = c.safeString(pkgIdx)?.trim().orEmpty()
                    .ifEmpty { channelMeta?.packageName.orEmpty() }
                if (packageName.isEmpty() || packageName == selfPkg) continue

                val installedMeta = resolveInstalledMeta(packageName, installedCache) ?: continue
                rawCountsCollector[packageName] = (rawCountsCollector[packageName] ?: 0) + 1

                val browsable = if (browsableIdx >= 0 && !c.isNull(browsableIdx)) {
                    c.getInt(browsableIdx)
                } else {
                    1
                }
                if (browsable == 0) continue

                val title = c.safeString(titleIdx)?.trim().orEmpty()
                if (title.isEmpty()) continue

                val durationMillis = if (durationIdx >= 0 && !c.isNull(durationIdx)) c.getLong(durationIdx) else 0L
                val positionMillis = if (posIdx >= 0 && !c.isNull(posIdx)) c.getLong(posIdx) else 0L

                val watchNextType = if (origin == WatchNextOrigin.WATCH_NEXT_PROVIDER &&
                    watchNextTypeIdx >= 0 &&
                    !c.isNull(watchNextTypeIdx)
                ) {
                    c.getInt(watchNextTypeIdx)
                } else {
                    null
                }
                if (origin == WatchNextOrigin.WATCH_NEXT_PROVIDER &&
                    WatchNextMapper.isWatchlistWithoutProgress(watchNextType, positionMillis)
                ) {
                    continue
                }

                val rowId = if (idIdx >= 0 && !c.isNull(idIdx)) c.getLong(idIdx) else items.size.toLong()
                val engagementMillis = if (engagementIdx >= 0 && !c.isNull(engagementIdx)) {
                    c.getLong(engagementIdx).coerceAtLeast(0L)
                } else {
                    0L
                }
                val artworkUri = WatchNextMapper.chooseArtworkUri(
                    posterArtUri = c.safeString(posterIdx),
                    thumbnailUri = c.safeString(thumbIdx),
                )

                items.add(
                    WatchNextProgramItem(
                        id = "${origin.name}_${packageName}_$rowId",
                        packageName = packageName,
                        appLabel = installedMeta.label,
                        title = title,
                        episodeTitle = c.safeString(episodeTitleIdx)?.trim()?.takeIf { it.isNotEmpty() },
                        seasonNumber = c.safeString(seasonIdx)?.trim()?.takeIf { it.isNotEmpty() },
                        episodeNumber = c.safeString(episodeIdx)?.trim()?.takeIf { it.isNotEmpty() },
                        posterUri = artworkUri,
                        intentUri = c.safeString(intentIdx)?.trim()?.takeIf { it.isNotEmpty() },
                        progressFraction = WatchNextMapper.computeProgressFraction(
                            positionMillis = positionMillis,
                            durationMillis = durationMillis,
                        ),
                        lastEngagementMillis = engagementMillis,
                        origin = origin,
                        isPriorityWatchNext = origin == WatchNextOrigin.WATCH_NEXT_PROVIDER &&
                            WatchNextMapper.isPriorityWatchNextEntry(watchNextType, positionMillis),
                        isFromContinueChannel = origin == WatchNextOrigin.PREVIEW_CHANNEL &&
                            (channelMeta?.isContinueName == true),
                    ),
                )
            }
        }
        return items
    }

    private fun queryCursorWithFallback(
        resolver: ContentResolver,
        uri: Uri,
        primaryProjection: Array<String>,
        fallbackProjection: Array<String>?,
    ): Cursor? {
        return try {
            resolver.query(uri, primaryProjection, null, null, null)
        } catch (err: Exception) {
            if (err is SecurityException || fallbackProjection == null) {
                throw err
            }
            if (err is IllegalArgumentException || err is SQLiteException) {
                resolver.query(uri, fallbackProjection, null, null, null)
            } else {
                throw err
            }
        }
    }

    private fun filterInstalledItems(
        items: List<WatchNextProgramItem>,
        installedCache: MutableMap<String, InstalledPackageMeta?>,
    ): List<WatchNextProgramItem> {
        val selfPkg = appContext.packageName
        return items.mapNotNull { item ->
            if (item.packageName.isBlank() || item.packageName == selfPkg) return@mapNotNull null
            val meta = resolveInstalledMeta(item.packageName, installedCache) ?: return@mapNotNull null
            item.copy(appLabel = meta.label)
        }
    }

    private fun buildProviderServiceMeta(
        wnCounts: Map<String, Int>,
        prevCounts: Map<String, Int>,
        chCounts: Map<String, Int>,
        installedCache: MutableMap<String, InstalledPackageMeta?>,
    ): Map<String, WatchNextPackageStats> {
        val allPackages = LinkedHashSet<String>()
        allPackages.addAll(wnCounts.keys)
        allPackages.addAll(prevCounts.keys)
        allPackages.addAll(chCounts.keys)

        val result = LinkedHashMap<String, WatchNextPackageStats>(allPackages.size)
        val selfPkg = appContext.packageName
        for (pkg in allPackages) {
            if (pkg.isBlank() || pkg == selfPkg) continue
            val meta = resolveInstalledMeta(pkg, installedCache)?.takeIf { it.isLaunchable } ?: continue
            result[pkg] = WatchNextPackageStats(
                packageName = pkg,
                appLabel = meta.label,
                activityName = meta.activityName,
                hasTvBanner = meta.hasTvBanner,
                watchNextCount = wnCounts[pkg] ?: 0,
                previewCount = prevCounts[pkg] ?: 0,
                channelCount = chCounts[pkg] ?: 0,
            )
        }
        return result
    }

    private fun resolveInstalledMeta(
        packageName: String,
        cache: MutableMap<String, InstalledPackageMeta?>,
    ): InstalledPackageMeta? {
        if (cache.containsKey(packageName)) {
            return cache[packageName]
        }
        val pm = appContext.packageManager
        val meta = runCatching {
            val appInfo = pm.getApplicationInfo(packageName, 0)
            val label = pm.getApplicationLabel(appInfo).toString().trim().ifEmpty { packageName }
            val component = pm.getLeanbackLaunchIntentForPackage(packageName)?.component
                ?: pm.getLaunchIntentForPackage(packageName)?.component
            val activityBanner = component?.let { comp ->
                runCatching { pm.getActivityInfo(comp, 0).banner }.getOrDefault(0)
            } ?: 0
            InstalledPackageMeta(
                label = label,
                activityName = component?.className.orEmpty(),
                hasTvBanner = appInfo.banner != 0 || activityBanner != 0,
                isLaunchable = component != null,
            )
        }.getOrNull()
        cache[packageName] = meta
        return meta
    }

    private fun Cursor.safeString(columnIndex: Int): String? {
        if (columnIndex < 0 || isNull(columnIndex)) return null
        return runCatching { getString(columnIndex) }.getOrNull()
    }

    private data class PreviewChannelMeta(
        val channelId: Long,
        val packageName: String,
        val displayName: String,
        val isContinueName: Boolean,
    )

    private data class InstalledPackageMeta(
        val label: String,
        val activityName: String,
        val hasTvBanner: Boolean,
        val isLaunchable: Boolean,
    )

    internal enum class DeepLinkScheme {
        INTENT_URI,
        ANDROID_APP_URI,
        VIEW_URI,
    }

    internal data class ParsedDeepLinkTarget(
        val scheme: DeepLinkScheme,
        val componentPackage: String?,
        val targetPackage: String?,
        val flags: Int,
    )

    companion object {
        private const val TAG = "PureGWatchNext"
        const val READ_TV_LISTINGS_PERMISSION = "android.permission.READ_TV_LISTINGS"
        private const val OBSERVER_DEBOUNCE_MS = 150L
        private const val NAVIGATION_REFRESH_MIN_INTERVAL_MS = 60_000L

        /**
         * Indica se o firmware atual declara [READ_TV_LISTINGS_PERMISSION] como permissão
         * perigosa/runtime (com diálogo para o utilizador), ao contrário de assinatura/privilegiada.
         */
        fun isReadTvListingsRuntimeRequestable(context: Context): Boolean {
            return runCatching {
                val info = context.packageManager.getPermissionInfo(READ_TV_LISTINGS_PERMISSION, 0)
                PermissionInfoCompat.getProtection(info) == PermissionInfo.PROTECTION_DANGEROUS
            }.getOrDefault(false)
        }
        internal fun classifyDeepLinkScheme(rawUri: String): DeepLinkScheme? {
            val trimmed = rawUri.trim()
            if (trimmed.isEmpty()) return null
            return when {
                trimmed.startsWith("intent:", ignoreCase = true) -> DeepLinkScheme.INTENT_URI
                trimmed.startsWith("android-app:", ignoreCase = true) -> DeepLinkScheme.ANDROID_APP_URI
                else -> DeepLinkScheme.VIEW_URI
            }
        }

        internal fun isSafeDeepLinkTarget(
            componentPackage: String?,
            targetPackage: String?,
            expectedPackage: String,
            ownPackageName: String,
        ): Boolean {
            val ownPkg = ownPackageName.trim()
            val expectedPkg = expectedPackage.trim()
            val compPkg = componentPackage?.trim()?.takeIf { it.isNotEmpty() }
            val explicitPkg = targetPackage?.trim()?.takeIf { it.isNotEmpty() }

            if (ownPkg.isNotEmpty() && (compPkg == ownPkg || explicitPkg == ownPkg)) {
                return false
            }
            if (expectedPkg.isNotEmpty()) {
                if (compPkg != null && compPkg != expectedPkg) return false
                if (explicitPkg != null && explicitPkg != expectedPkg) return false
            }
            return true
        }

        internal fun sanitizeDeepLinkFlags(flags: Int): Int =
            (flags and URI_GRANT_FLAGS_MASK.inv()) or Intent.FLAG_ACTIVITY_NEW_TASK

        internal fun sanitizeDeepLinkTarget(
            rawUri: String,
            expectedPackage: String,
            ownPackageName: String,
            parser: (String, DeepLinkScheme) -> ParsedDeepLinkTarget?,
        ): ParsedDeepLinkTarget? {
            val scheme = classifyDeepLinkScheme(rawUri) ?: return null
            val parsed = runCatching { parser(rawUri.trim(), scheme) }.getOrNull() ?: return null
            if (!isSafeDeepLinkTarget(
                    componentPackage = parsed.componentPackage,
                    targetPackage = parsed.targetPackage,
                    expectedPackage = expectedPackage,
                    ownPackageName = ownPackageName,
                )
            ) {
                return null
            }
            return parsed.copy(flags = sanitizeDeepLinkFlags(parsed.flags))
        }

        /**
         * Constrói um [Intent] seguro a partir de um URI de deep link externo (`intent:`,
         * `android-app:` ou URI genérico): bloqueia redirecionamento para componentes da própria
         * launcher ([ownPackageName]), valida contra [expectedPackage], limpa `selector` e remove
         * quaisquer flags `FLAG_GRANT_*_URI_PERMISSION`.
         */
        fun buildSafeDeepLinkIntent(
            rawUri: String,
            expectedPackage: String,
            ownPackageName: String,
        ): Intent? {
            val trimmed = rawUri.trim()
            val scheme = classifyDeepLinkScheme(trimmed) ?: return null
            val parsed = runCatching {
                when (scheme) {
                    DeepLinkScheme.INTENT_URI -> Intent.parseUri(trimmed, Intent.URI_INTENT_SCHEME)
                    DeepLinkScheme.ANDROID_APP_URI -> Intent.parseUri(trimmed, Intent.URI_ANDROID_APP_SCHEME)
                    DeepLinkScheme.VIEW_URI -> Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
                }
            }.getOrNull() ?: return null

            if (!isSafeDeepLinkTarget(
                    componentPackage = parsed.component?.packageName,
                    targetPackage = parsed.`package`,
                    expectedPackage = expectedPackage,
                    ownPackageName = ownPackageName,
                )
            ) {
                return null
            }

            return parsed.apply {
                selector = null
                flags = sanitizeDeepLinkFlags(flags)
            }
        }

        private const val ADB_FAILURE_COOLDOWN_MS = 10L * 60L * 1000L
        internal const val URI_GRANT_FLAGS_MASK =
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                Intent.FLAG_GRANT_PREFIX_URI_PERMISSION

        private val WATCH_NEXT_PROJECTION = arrayOf(
            BaseColumns._ID,
            TvContractCompat.WatchNextPrograms.COLUMN_PACKAGE_NAME,
            TvContract.Programs.COLUMN_TITLE,
            TvContract.Programs.COLUMN_EPISODE_TITLE,
            TvContract.Programs.COLUMN_SEASON_DISPLAY_NUMBER,
            TvContract.Programs.COLUMN_EPISODE_DISPLAY_NUMBER,
            TvContract.Programs.COLUMN_POSTER_ART_URI,
            TvContract.Programs.COLUMN_THUMBNAIL_URI,
            TvContractCompat.WatchNextPrograms.COLUMN_INTENT_URI,
            TvContractCompat.WatchNextPrograms.COLUMN_DURATION_MILLIS,
            TvContractCompat.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS,
            TvContractCompat.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS,
            TvContractCompat.WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE,
            TvContractCompat.WatchNextPrograms.COLUMN_BROWSABLE,
        )

        private val WATCH_NEXT_MINIMAL_PROJECTION = arrayOf(
            BaseColumns._ID,
            TvContractCompat.WatchNextPrograms.COLUMN_PACKAGE_NAME,
            TvContract.Programs.COLUMN_TITLE,
            TvContract.Programs.COLUMN_POSTER_ART_URI,
            TvContract.Programs.COLUMN_THUMBNAIL_URI,
            TvContractCompat.WatchNextPrograms.COLUMN_INTENT_URI,
            TvContractCompat.WatchNextPrograms.COLUMN_DURATION_MILLIS,
            TvContractCompat.WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS,
            TvContractCompat.WatchNextPrograms.COLUMN_BROWSABLE,
        )

        // Nunca incluir watch_next_type nem last_engagement_time_utc_millis aqui (SQLiteException em preview_program)
        private val PREVIEW_PROGRAM_PROJECTION = arrayOf(
            BaseColumns._ID,
            TvContractCompat.PreviewPrograms.COLUMN_CHANNEL_ID,
            TvContractCompat.PreviewPrograms.COLUMN_PACKAGE_NAME,
            TvContract.Programs.COLUMN_TITLE,
            TvContract.Programs.COLUMN_EPISODE_TITLE,
            TvContract.Programs.COLUMN_SEASON_DISPLAY_NUMBER,
            TvContract.Programs.COLUMN_EPISODE_DISPLAY_NUMBER,
            TvContract.Programs.COLUMN_POSTER_ART_URI,
            TvContract.Programs.COLUMN_THUMBNAIL_URI,
            TvContractCompat.PreviewPrograms.COLUMN_INTENT_URI,
            TvContractCompat.PreviewPrograms.COLUMN_DURATION_MILLIS,
            TvContractCompat.PreviewPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS,
            TvContractCompat.PreviewPrograms.COLUMN_BROWSABLE,
        )

        private val PREVIEW_PROGRAM_MINIMAL_PROJECTION = arrayOf(
            BaseColumns._ID,
            TvContractCompat.PreviewPrograms.COLUMN_CHANNEL_ID,
            TvContractCompat.PreviewPrograms.COLUMN_PACKAGE_NAME,
            TvContract.Programs.COLUMN_TITLE,
            TvContract.Programs.COLUMN_POSTER_ART_URI,
            TvContract.Programs.COLUMN_THUMBNAIL_URI,
            TvContractCompat.PreviewPrograms.COLUMN_INTENT_URI,
            TvContractCompat.PreviewPrograms.COLUMN_DURATION_MILLIS,
            TvContractCompat.PreviewPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS,
            TvContractCompat.PreviewPrograms.COLUMN_BROWSABLE,
        )

        private val CHANNELS_PROJECTION = arrayOf(
            BaseColumns._ID,
            TvContractCompat.Channels.COLUMN_DISPLAY_NAME,
            TvContractCompat.Channels.COLUMN_PACKAGE_NAME,
            TvContractCompat.Channels.COLUMN_TYPE,
        )
    }
}

internal object WatchNextAdbCooldownPolicy {
    const val STATUS_CONNECTED = "CONNECTED"
    const val STATUS_AWAITING_AUTHORIZATION = "AWAITING_AUTHORIZATION"
    const val STATUS_TIMEOUT = "TIMEOUT"

    private fun normalizedStatus(adbStatus: String?): String =
        adbStatus?.trim()?.uppercase(Locale.ROOT).orEmpty()

    fun shouldClearCooldown(adbStatus: String?): Boolean =
        normalizedStatus(adbStatus) == STATUS_CONNECTED

    fun shouldStartCooldown(adbStatus: String?, hasAdbData: Boolean): Boolean {
        if (hasAdbData) return false
        val status = normalizedStatus(adbStatus)
        return status != STATUS_CONNECTED &&
            status != STATUS_AWAITING_AUTHORIZATION &&
            status != STATUS_TIMEOUT
    }
}
