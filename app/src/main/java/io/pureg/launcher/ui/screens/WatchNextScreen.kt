package io.pureg.launcher.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import coil3.compose.rememberAsyncImagePainter
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.coroutines.runSuspendCatching
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.AdaptiveAccentCache
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.watchnext.ContinueWatchingItem
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.watchnext.WatchNextServiceShelf
import io.pureg.launcher.feature.watchnext.toContinueWatchingItem
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.ContinueWatchingHeroBackdrop
import io.pureg.launcher.ui.components.ContinueWatchingHeroInfoBlock
import io.pureg.launcher.ui.components.ContinueWatchingHeroLogic
import io.pureg.launcher.ui.components.PureGLoadingRow
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.expressiveFocusChrome
import kotlinx.coroutines.delay
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground
import io.pureg.launcher.ui.themes.glass.GlassWatchNextSheet
import io.pureg.launcher.ui.themes.material.MaterialWatchNextContent
import io.pureg.launcher.ui.themes.nothing.NothingWatchNextContent

/**
 * Ecrã Continuar a Ver redesenhado:
 * - Uma fila horizontal (`LazyRow`) por cada serviço ativo com conteúdos, dentro de `LazyColumn` vertical;
 * - Cabeçalho por serviço com logótipo/ícone oficial da app via `PackageManager` + nome legível;
 * - Cartões panorâmicos 16:9 limpos sem badge redundante do nome da app sobre as capas;
 * - Estado vazio amigável com atalho direto para Definições → Continuar a Ver → Serviços de Streaming.
 */
@Composable
fun WatchNextScreen(
    uiState: LauncherUiState,
    onRefresh: () -> Unit,
    onOpenServicesSettings: () -> Unit,
    onRequestListingPermission: () -> Unit,
    onOpenAppPermissionSettings: () -> Unit,
    onOpenProgram: (WatchNextProgramItem) -> Unit,
    modifier: Modifier = Modifier,
    onPlayContinueWatching: (ContinueWatchingItem) -> Unit = {},
    onEnrichContinueWatching: suspend (ContinueWatchingItem) -> ContinueWatchingItem = { it },
    onCardFormatChange: (WatchNextCardFormat) -> Unit = {},
    topContentPadding: androidx.compose.ui.unit.Dp = 6.dp,
    topBarFocusRequester: FocusRequester? = null,
    firstContentFocusRequester: FocusRequester? = null,
    topActionsFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val performanceProfile = LocalPerformanceProfile.current
    val watchNext = uiState.watchNextData
    val shelves = uiState.watchNextShelves
    val cardFormat = uiState.watchNextCardFormat
    val showDiagnostics = uiState.showWatchNextDiagnostics
    val diagnosticText = uiState.watchNextDiagnosticText
    var pendingRefreshToast by remember { mutableStateOf(false) }
    var focusedProgram by remember { mutableStateOf<WatchNextProgramItem?>(null) }
    var activeHeroItem by remember { mutableStateOf<ContinueWatchingItem?>(null) }
    val enrichedPosterUrls = uiState.watchNextPosterUrls
    // Dono do requester de descida da TopBar (WatchNext): PRIMEIRO item visível da
    // grelha ativa. Um único estado partilhado mantém as grelhas dos vários perfis
    // sincronizadas; after scroll, o item 0 pode sair da composição e perder o foco.
    val watchNextGridState = rememberLazyGridState()
    val firstVisibleWatchNextIndex by remember(watchNextGridState) {
        derivedStateOf { watchNextGridState.firstVisibleItemIndex }
    }

    val candidateProgram = focusedProgram ?: shelves.firstOrNull()?.items?.firstOrNull()
    val heroEnabled = uiState.continueWatchingHeroEnabled
    val ultraLightActive = performanceProfile.ultraLightActive

    LaunchedEffect(
        candidateProgram?.id,
        heroEnabled,
        ultraLightActive,
        uiState.continueWatchingItems,
        uiState.tmdbEnrichmentEnabled,
    ) {
        if (!heroEnabled || ultraLightActive || candidateProgram == null) {
            activeHeroItem = null
            return@LaunchedEffect
        }
        val baseItem = uiState.continueWatchingItems.firstOrNull { item ->
            item.id == candidateProgram.id ||
                (item.packageName == candidateProgram.packageName && item.title == candidateProgram.title)
        } ?: candidateProgram.toContinueWatchingItem()

        if (activeHeroItem != null) {
            delay(ContinueWatchingHeroLogic.FOCUS_DEBOUNCE_MS)
        }
        activeHeroItem = baseItem
        if (uiState.tmdbEnrichmentEnabled) {
            val enriched = runSuspendCatching { onEnrichContinueWatching(baseItem) }.getOrDefault(baseItem)
            activeHeroItem = enriched
        }
    }

    LaunchedEffect(watchNext.isLoading, watchNext.lastUpdatedAtMillis, showDiagnostics, diagnosticText) {
        if (pendingRefreshToast && !watchNext.isLoading) {
            pendingRefreshToast = false
            if (showDiagnostics && !diagnosticText.isNullOrBlank()) {
                Toast.makeText(context, diagnosticText, Toast.LENGTH_LONG).show()
            }
        }
    }

    val showHero = ContinueWatchingHeroLogic.shouldShowHeroBackdrop(
        heroEnabled = heroEnabled,
        ultraLightActive = ultraLightActive,
        activeItem = activeHeroItem,
    )
    val heroBackdropUrl = ContinueWatchingHeroLogic.resolveBackdropUrl(
        heroEnabled = heroEnabled,
        ultraLightActive = ultraLightActive,
        activeItem = activeHeroItem,
    )

    val scheme = LocalPureGVisualScheme.current
    // Nothing: ecrã técnico plano (sem backdrop cinematográfico) — fundo é a grelha dot-matrix.
    val isDarkCinemaBackdrop = showHero && shelves.isNotEmpty() && !scheme.isDay &&
        scheme.profile != PureGDesignProfile.NOTHING_DOT

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (scheme.profile == PureGDesignProfile.NOTHING_DOT) {
                    Modifier.nothingDotMatrixBackground(scheme)
                } else {
                    Modifier
                },
            ),
    ) {
        if (shelves.isNotEmpty() && scheme.profile != PureGDesignProfile.MATERIAL_TONAL &&
            scheme.profile != PureGDesignProfile.NOTHING_DOT
        ) {
            ContinueWatchingHeroBackdrop(
                backdropUrl = heroBackdropUrl,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topContentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        // 1. Cabeçalho fixo com ações e barra técnica opcional (oculta por defeito)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val canTriggerPermissionGrant = watchNext.needsPermissionPrompt &&
                    (watchNext.canRequestRuntimePermission || uiState.debloatCapability.isCompanionReady)
                if (canTriggerPermissionGrant || shelves.isEmpty()) {
                    val headerActionNavModifier = Modifier.focusProperties {
                        if (topBarFocusRequester != null) {
                            up = topBarFocusRequester
                        }
                        if (shelves.isNotEmpty() && firstContentFocusRequester != null) {
                            down = firstContentFocusRequester
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (canTriggerPermissionGrant) {
                            WatchNextActionPillButton(
                                label = stringResource(R.string.watch_next_permission_grant),
                                icon = Icons.Rounded.Check,
                                highlighted = true,
                                darkCinemaAdapted = isDarkCinemaBackdrop,
                                onClick = onRequestListingPermission,
                                modifier = headerActionNavModifier.then(
                                    if (topActionsFocusRequester != null) {
                                        Modifier.focusRequester(topActionsFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                ),
                            )
                        }

                        WatchNextActionPillButton(
                            label = stringResource(R.string.watch_next_services_button),
                            icon = Icons.Rounded.Settings,
                            highlighted = false,
                            darkCinemaAdapted = isDarkCinemaBackdrop,
                            onClick = onOpenServicesSettings,
                            modifier = headerActionNavModifier.then(
                                if (!canTriggerPermissionGrant && topActionsFocusRequester != null) {
                                    Modifier.focusRequester(topActionsFocusRequester)
                                } else {
                                    Modifier
                                },
                            ),
                        )

                        WatchNextActionPillButton(
                            label = stringResource(R.string.watch_next_refresh),
                            icon = Icons.Rounded.Refresh,
                            highlighted = false,
                            darkCinemaAdapted = isDarkCinemaBackdrop,
                            onClick = {
                                pendingRefreshToast = showDiagnostics
                                onRefresh()
                            },
                            modifier = headerActionNavModifier,
                        )
                    }
                }
            }

            if (showDiagnostics && !diagnosticText.isNullOrBlank()) {
                WatchNextDiagnosticBar(summary = diagnosticText)
            }
        }

        // 2. Conteúdo principal: filas independentes por serviço ou estado vazio/permissão
        when {
            watchNext.isLoading && shelves.isEmpty() -> {
                Box(modifier = Modifier.padding(horizontal = 48.dp)) {
                    PureGLoadingRow(
                        title = stringResource(R.string.watch_next_title),
                        description = stringResource(R.string.watch_next_loading),
                    )
                }
            }

            shelves.isNotEmpty() -> {
                val layoutDirection = LocalLayoutDirection.current
                val flatQueueEntries = remember(shelves) {
                    shelves.flatMap { shelf -> shelf.items.map { item -> shelf to item } }
                }
                val queueFocusRequesters = remember(flatQueueEntries.size) {
                    List(flatQueueEntries.size) { FocusRequester() }
                }
                var activeQueueIndex by remember(flatQueueEntries.size) { mutableStateOf(0) }
                var selectedServicePkg by remember(shelves) { mutableStateOf<String?>(null) }
                val filteredQueueEntries = remember(flatQueueEntries, selectedServicePkg) {
                    if (selectedServicePkg == null) {
                        flatQueueEntries
                    } else {
                        flatQueueEntries.filter { it.first.packageName == selectedServicePkg }
                    }.ifEmpty { flatQueueEntries }
                }
                val activeQueueEntry = flatQueueEntries.getOrNull(activeQueueIndex) ?: flatQueueEntries.firstOrNull()
                val activeQueueRequester = queueFocusRequesters.getOrNull(activeQueueIndex) ?: firstContentFocusRequester

                val previewItem = remember(activeHeroItem, activeQueueEntry, uiState.continueWatchingItems, enrichedPosterUrls) {
                    activeHeroItem ?: activeQueueEntry?.second?.let { prog ->
                        uiState.continueWatchingItems.firstOrNull { item ->
                            item.id == prog.id ||
                                (item.packageName == prog.packageName && item.title == prog.title)
                        } ?: prog.toContinueWatchingItem()
                    }
                }
                val previewCardImageUrl = remember(previewItem, activeQueueEntry, enrichedPosterUrls) {
                    previewItem?.preferredHeroBackdropUrl
                        ?: activeQueueEntry?.second?.posterUri
                        ?: activeQueueEntry?.second?.let { enrichedPosterUrls[it.id] }
                }
                val handleOpenProgram: (WatchNextProgramItem) -> Unit = { program ->
                    val simklMatch = uiState.continueWatchingItems.firstOrNull {
                        it.source == io.pureg.launcher.feature.watchnext.ContinueWatchingSourceType.SIMKL &&
                            it.id == program.id
                    }
                    if (simklMatch != null) {
                        onPlayContinueWatching(simklMatch)
                    } else {
                        onOpenProgram(program)
                    }
                }
                val playCallback: (ContinueWatchingItem) -> Unit = { item ->
                    if (item.source == io.pureg.launcher.feature.watchnext.ContinueWatchingSourceType.SIMKL) {
                        onPlayContinueWatching(item)
                    } else {
                        val matchingProgram = activeQueueEntry?.second
                            ?: focusedProgram
                            ?: shelves.asSequence().flatMap { it.items.asSequence() }
                                .firstOrNull { it.id == item.id }
                        if (matchingProgram != null) {
                            onOpenProgram(matchingProgram)
                        } else {
                            onPlayContinueWatching(item)
                        }
                    }
                }

                when (scheme.profile) {
                    PureGDesignProfile.GLASS_CRISTAL -> {
                        GlassWatchNextSheet(
                            shelves = shelves,
                            entries = flatQueueEntries,
                            cardFormat = cardFormat,
                            enrichedPosterUrls = enrichedPosterUrls,
                            activeQueueIndex = activeQueueIndex,
                            previewItem = previewItem,
                            onActiveQueueIndexChange = { activeQueueIndex = it },
                            onProgramFocused = { focusedProgram = it },
                            onOpenProgram = handleOpenProgram,
                            onResumePreview = { previewItem?.let(playCallback) },
                            gridState = watchNextGridState,
                            firstVisibleWatchNextIndex = firstVisibleWatchNextIndex,
                            firstContentFocusRequester = firstContentFocusRequester,
                            upFocusRequester = topBarFocusRequester,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                    }

                    PureGDesignProfile.NOTHING_DOT -> {
                        NothingWatchNextContent(
                            shelves = shelves,
                            entries = flatQueueEntries,
                            cardFormat = cardFormat,
                            enrichedPosterUrls = enrichedPosterUrls,
                            activeQueueIndex = activeQueueIndex,
                            onActiveQueueIndexChange = { activeQueueIndex = it },
                            onProgramFocused = { focusedProgram = it },
                            onOpenProgram = handleOpenProgram,
                            gridState = watchNextGridState,
                            firstVisibleWatchNextIndex = firstVisibleWatchNextIndex,
                            firstContentFocusRequester = firstContentFocusRequester,
                            upFocusRequester = topBarFocusRequester,
                            navTitle = stringResource(R.string.nav_watch_next),
                            queueTitle = stringResource(R.string.watch_next_queue_title),
                            countLabel = if (flatQueueEntries.size == 1) {
                                stringResource(R.string.watch_next_queue_count_one)
                            } else {
                                stringResource(R.string.watch_next_queue_count_other, flatQueueEntries.size)
                            },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                    }

                    PureGDesignProfile.MATERIAL_TONAL -> {
                        MaterialWatchNextContent(
                            shelves = shelves,
                            cardFormat = cardFormat,
                            enrichedPosterUrls = enrichedPosterUrls,
                            activeQueueIndex = activeQueueIndex,
                            onActiveQueueIndexChange = { activeQueueIndex = it },
                            onProgramFocused = { focusedProgram = it },
                            onOpenProgram = handleOpenProgram,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            upFocusRequester = topBarFocusRequester,
                            firstContentFocusRequester = firstContentFocusRequester,
                        )
                    }
                }
            }

            watchNext.accessRestricted -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    WatchNextRestrictedStateCard(
                        isStandardOemRestricted = !uiState.debloatCapability.isCompanionReady &&
                            watchNext.isOemPermissionRestricted,
                        onConfigureServices = onOpenServicesSettings,
                    )
                }
            }

            watchNext.needsPermissionPrompt -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    WatchNextPermissionCard(
                        canOpenAppSettings = watchNext.canRequestRuntimePermission,
                        onGrantPermission = onRequestListingPermission,
                        onOpenAppSettings = onOpenAppPermissionSettings,
                        onConfigureServices = onOpenServicesSettings,
                    )
                }
            }

            else -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    WatchNextEmptyStateCard(
                        onConfigureServices = onOpenServicesSettings,
                        upFocusRequester = topActionsFocusRequester ?: topBarFocusRequester,
                    )
                }
            }
        }
        }
    }
}

/**
 * Botão tonal discreto para cabeçalho e estados vazios.
 */
@Composable
private fun WatchNextActionPillButton(
    label: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    darkCinemaAdapted: Boolean = false,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val buttonShape = RoundedCornerShape(scheme.pillRadius)
    val resolvedContainerColor = when {
        highlighted -> scheme.primary
        darkCinemaAdapted && !scheme.isDay -> scheme.topBarFloatingBackground
        else -> scheme.topBarFloatingBackground
    }
    val resolvedContentColor = when {
        highlighted -> scheme.onPrimary
        darkCinemaAdapted && !scheme.isDay -> Color.White
        else -> scheme.onSurface
    }
    val resolvedBorderColor = when {
        highlighted -> scheme.primary
        darkCinemaAdapted && !scheme.isDay -> Color(0x3DFFFFFF)
        else -> scheme.itemNormalBorder
    }

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = buttonShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = resolvedContainerColor,
            contentColor = resolvedContentColor,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(if (highlighted) scheme.selectedBorderWidth else 1.dp, resolvedBorderColor),
                shape = buttonShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = buttonShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = scheme.labelFont,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

@Composable
private fun WatchNextServiceFilterRow(
    label: String,
    selected: Boolean,
    scheme: PureGVisualScheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val pillShape = RoundedCornerShape(scheme.pillRadius)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = pillShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) scheme.itemSelectedBg else scheme.itemNormalBg,
            contentColor = if (selected) scheme.itemSelectedText else scheme.itemNormalText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = if (selected) scheme.selectedBorderWidth else 1.dp,
                    color = if (selected) scheme.itemSelectedBorder else scheme.itemNormalBorder,
                ),
                shape = pillShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = pillShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = scheme.labelFont,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}

/**
 * Cartão horizontal da fila "Na tua fila" (Master-Detail Stitch 02):
 * - Miniatura 16:9 à esquerda (`124 × 70.dp`);
 * - Título, origem, episódio/progresso e barra de progresso em gradiente/ciano à direita.
 */
@Composable
private fun WatchNextPanoramicCard(
    item: WatchNextProgramItem,
    shelf: WatchNextServiceShelf,
    cardFormat: WatchNextCardFormat,
    overridePosterUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    surfaceModifier: Modifier = Modifier,
    isActiveQueueSelection: Boolean = false,
    useSchemeSurface: Boolean = false,
    indexBadge: String? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val context = LocalContext.current
    val profile = LocalPerformanceProfile.current
    val ultraLight = profile.ultraLightActive
    val isPosterMode = cardFormat == WatchNextCardFormat.POSTER
    val posterWidthPx = when {
        isPosterMode && ultraLight -> 180
        isPosterMode -> 240
        ultraLight -> 224
        else -> 320
    }
    val posterHeightPx = when {
        isPosterMode && ultraLight -> 260
        isPosterMode -> 360
        ultraLight -> 126
        else -> 180
    }
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val thumbShape = RoundedCornerShape(10.dp)
    var isFocused by remember { mutableStateOf(false) }
    val resolvedArtworkUri = overridePosterUrl?.takeIf { it.isNotBlank() } ?: item.posterUri
    var posterLoadFailed by remember(resolvedArtworkUri) { mutableStateOf(false) }
    val metadataSubtitle = buildItemMetadataSubtitle(item)
    val resolvedCardBg = when {
        useSchemeSurface && isActiveQueueSelection -> scheme.surfaceContainerHighest
        useSchemeSurface -> scheme.cardSurface.copy(alpha = if (scheme.isDay) 0.94f else 0.88f)
        isActiveQueueSelection -> scheme.hudSurfaceFocused
        else -> scheme.hudSurface
    }
    val resolvedTextPrimary = if (useSchemeSurface) scheme.onSurface else scheme.wallpaperText
    val resolvedTextSecondary = if (useSchemeSurface) scheme.onSurfaceVariant else scheme.wallpaperTextMuted

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .then(surfaceModifier)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = resolvedCardBg,
            contentColor = resolvedTextPrimary,
            focusedContainerColor = if (useSchemeSurface) scheme.surfaceContainerHighest else scheme.hudSurfaceFocused,
            focusedContentColor = resolvedTextPrimary,
            pressedContainerColor = if (useSchemeSurface) scheme.surfaceContainerHighest else scheme.hudSurfaceFocused,
            pressedContentColor = resolvedTextPrimary,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = if (isActiveQueueSelection) scheme.selectedBorderWidth else 1.dp,
                    color = when {
                        isActiveQueueSelection && useSchemeSurface -> scheme.itemSelectedBorder
                        isActiveQueueSelection -> scheme.accent.copy(alpha = 0.72f)
                        useSchemeSurface -> scheme.itemNormalBorder
                        else -> scheme.hudBorder
                    },
                ),
                shape = cardShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = cardShape,
            ),
            pressedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = cardShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Miniatura à esquerda
            Box(
                modifier = Modifier
                    .width(if (isPosterMode) 56.dp else 120.dp)
                    .height(if (isPosterMode) 82.dp else 68.dp)
                    .clip(thumbShape)
                    .background(scheme.hudSurfaceFocused),
            ) {
                val validPosterUri = resolvedArtworkUri?.takeIf { it.isNotBlank() && !posterLoadFailed }
                if (validPosterUri != null) {
                    val posterBitmapConfig = if (profile.preferRgb565) {
                        Bitmap.Config.RGB_565
                    } else {
                        Bitmap.Config.ARGB_8888
                    }
                    val request = remember(
                        validPosterUri,
                        posterWidthPx,
                        posterHeightPx,
                        posterBitmapConfig,
                        profile.preferRgb565,
                    ) {
                        ImageRequest.Builder(context)
                            .data(validPosterUri)
                            .size(posterWidthPx, posterHeightPx)
                            .bitmapConfig(posterBitmapConfig)
                            .allowRgb565(profile.preferRgb565)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        onError = { posterLoadFailed = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    WatchNextPosterAppFallback(
                        packageName = shelf.packageName,
                        activityName = shelf.activityName,
                        appLabel = shelf.appLabel,
                        hasTvBanner = shelf.hasTvBanner,
                    )
                }
            }

            // Metadados + barra de progresso à direita
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (indexBadge != null) "[$indexBadge] ${item.title}" else item.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = if (useSchemeSurface) scheme.headlineFont else MaterialTheme.typography.titleMedium.fontFamily,
                            fontSize = 15.sp,
                            lineHeight = 19.sp,
                            fontWeight = if (isFocused || isActiveQueueSelection) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        color = resolvedTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = shelf.appLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = if (useSchemeSurface) scheme.labelFont else MaterialTheme.typography.labelMedium.fontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (isFocused || isActiveQueueSelection) scheme.accent else resolvedTextSecondary,
                        modifier = Modifier
                            .widthIn(max = 160.dp)
                            .background(
                                color = if (isFocused || isActiveQueueSelection) {
                                    scheme.activeAccent.copy(alpha = 0.22f)
                                } else {
                                    resolvedTextPrimary.copy(alpha = 0.08f)
                                },
                                shape = CircleShape,
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!metadataSubtitle.isNullOrBlank()) {
                    Text(
                        text = metadataSubtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = if (useSchemeSurface) scheme.bodyFont else MaterialTheme.typography.bodyMedium.fontFamily,
                            fontSize = 13.sp,
                        ),
                        color = resolvedTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Visible,
                    )
                }

                if (item.progressFraction != null && item.progressFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 3.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(resolvedTextPrimary.copy(alpha = 0.14f)),
                    ) {
                        val barModifier = Modifier
                            .fillMaxWidth(item.progressFraction.coerceIn(0.03f, 1f))
                            .height(5.dp)
                        if (isFocused || isActiveQueueSelection) {
                            Box(modifier = barModifier.background(scheme.accentBarBrush, CircleShape))
                        } else {
                            Box(modifier = barModifier.background(scheme.accent, CircleShape))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WatchNextPosterAppFallback(
    packageName: String,
    activityName: String,
    appLabel: String,
    hasTvBanner: Boolean,
) {
    val scheme = LocalPureGVisualScheme.current
    val profile = LocalPerformanceProfile.current
    var fallbackFailed by remember(packageName) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.cardSurface),
        contentAlignment = Alignment.Center,
    ) {
        if (!fallbackFailed && packageName.isNotBlank()) {
            val request = remember(
                packageName,
                activityName,
                hasTvBanner,
                profile.preferRgb565,
            ) {
                AppIconRequest(
                    packageName = packageName,
                    activityName = activityName,
                    preferBanner = hasTvBanner,
                    targetWidthPx = 160,
                    targetHeightPx = if (hasTvBanner) 90 else 160,
                    preferRgb565 = profile.preferRgb565,
                    padNonAdaptiveIcon = !hasTvBanner,
                )
            }
            AsyncImage(
                model = request,
                contentDescription = appLabel,
                contentScale = ContentScale.Fit,
                onError = { fallbackFailed = true },
                modifier = if (hasTvBanner) {
                    Modifier.size(width = 136.dp, height = 76.dp)
                } else {
                    Modifier.size(64.dp)
                },
            )
        } else {
            Icon(
                painter = painterResource(id = R.drawable.ic_play_tv),
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(42.dp),
            )
        }
    }
}

@Composable
internal fun buildItemMetadataSubtitle(item: WatchNextProgramItem): String? {
    val episodePart = when {
        !item.seasonNumber.isNullOrBlank() && !item.episodeNumber.isNullOrBlank() ->
            stringResource(R.string.watch_next_episode_format, item.seasonNumber, item.episodeNumber)

        !item.episodeTitle.isNullOrBlank() ->
            item.episodeTitle

        else -> null
    }

    val progressPart = if (item.progressFraction != null && item.progressFraction > 0f) {
        "${(item.progressFraction * 100).toInt()}%"
    } else {
        null
    }

    return when {
        episodePart != null && progressPart != null -> "$episodePart · $progressPart"
        episodePart != null -> episodePart
        progressPart != null -> progressPart
        else -> null
    }
}

@Composable
private fun WatchNextPermissionCard(
    canOpenAppSettings: Boolean,
    onGrantPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onConfigureServices: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    Surface(
        modifier = modifier.widthIn(max = if (scheme.profile.isGlass) 560.dp else 620.dp),
        shape = cardShape,
        colors = SurfaceDefaults.colors(
            containerColor = scheme.sheetSurface,
            contentColor = scheme.onSurface,
        ),
        border = if (scheme.profile.isMaterial) {
            Border.None
        } else {
            Border(BorderStroke(1.dp, scheme.sheetBorder), shape = cardShape)
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        color = scheme.primary.copy(alpha = 0.16f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(26.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.watch_next_permission_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp,
                ),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.watch_next_permission_desc),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 14.sp,
                ),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 520.dp),
            )

            Spacer(modifier = Modifier.height(20.dp))

            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WatchNextActionPillButton(
                    label = stringResource(R.string.watch_next_permission_grant),
                    icon = Icons.Rounded.Check,
                    highlighted = true,
                    onClick = onGrantPermission,
                )
                if (canOpenAppSettings) {
                    WatchNextActionPillButton(
                        label = stringResource(R.string.watch_next_permission_open_settings),
                        icon = Icons.Rounded.Settings,
                        highlighted = false,
                        onClick = onOpenAppSettings,
                    )
                }
                WatchNextActionPillButton(
                    label = stringResource(R.string.watch_next_configure_services),
                    icon = Icons.Rounded.Settings,
                    highlighted = false,
                    onClick = onConfigureServices,
                )
            }
        }
    }
}

/**
 * Estado vazio leve e arejado com atalho direto para configurar serviços nas Definições.
 */
@Composable
private fun WatchNextEmptyStateCard(
    onConfigureServices: () -> Unit,
    upFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    Surface(
        modifier = modifier.widthIn(max = 600.dp),
        shape = cardShape,
        colors = SurfaceDefaults.colors(
            containerColor = scheme.sheetSurface,
            contentColor = scheme.onSurface,
        ),
        border = if (scheme.profile.isMaterial) {
            Border.None
        } else {
            Border(BorderStroke(1.dp, scheme.sheetBorder), shape = cardShape)
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        color = scheme.primary.copy(alpha = 0.16f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_play_tv),
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(26.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.watch_next_empty_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp,
                ),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.watch_next_empty_desc),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 14.sp,
                ),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 520.dp),
            )

            Spacer(modifier = Modifier.height(20.dp))

            WatchNextActionPillButton(
                label = stringResource(R.string.watch_next_configure_services),
                icon = Icons.Rounded.Settings,
                highlighted = true,
                onClick = onConfigureServices,
                modifier = if (upFocusRequester != null) {
                    Modifier.focusProperties { up = upFocusRequester }
                } else {
                    Modifier
                },
            )
        }
    }
}

/**
 * Estado restrito por firmware da TV (cartão translúcido centrado estilo Stitch).
 */
@Composable
private fun WatchNextRestrictedStateCard(
    isStandardOemRestricted: Boolean,
    onConfigureServices: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(scheme.cardRadius)
    Surface(
        modifier = modifier
            .widthIn(max = 620.dp)
            .padding(horizontal = 24.dp),
        shape = shape,
        colors = SurfaceDefaults.colors(
            containerColor = scheme.sheetSurface,
            contentColor = scheme.onSurface,
        ),
        border = if (scheme.profile.isMaterial) {
            Border.None
        } else {
            Border(BorderStroke(1.dp, scheme.sheetBorder), shape = shape)
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        color = scheme.tertiary.copy(alpha = 0.16f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_play_tv),
                    contentDescription = null,
                    tint = scheme.tertiary,
                    modifier = Modifier.size(28.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(
                    if (isStandardOemRestricted) {
                        R.string.watch_next_restricted_oem_standard_title
                    } else {
                        R.string.watch_next_restricted_title
                    },
                ),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp,
                ),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(
                    if (isStandardOemRestricted) {
                        R.string.watch_next_restricted_oem_standard_desc
                    } else {
                        R.string.watch_next_restricted_desc
                    },
                ),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 14.sp,
                ),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 520.dp),
            )

            Spacer(modifier = Modifier.height(20.dp))

            WatchNextActionPillButton(
                label = stringResource(R.string.watch_next_configure_services),
                icon = Icons.Rounded.Settings,
                highlighted = false,
                onClick = onConfigureServices,
            )
        }
    }
}

/**
 * Barra tonal discreta com diagnóstico técnico detalhado por serviço.
 */
@Composable
private fun WatchNextDiagnosticBar(
    summary: String,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = SurfaceDefaults.colors(
            containerColor = scheme.sheetSurface,
            contentColor = scheme.onSurfaceVariant,
        ),
        border = Border(
            border = BorderStroke(1.dp, scheme.sheetBorder),
            shape = RoundedCornerShape(12.dp),
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_shield_clean),
                contentDescription = null,
                tint = scheme.secondary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Renderiza capas em Continuar a Ver sem cortar posters verticais dentro de cartões panorâmicos 16:9:
 * imagens panorâmicas preenchem o cartão (`Crop`), enquanto posters verticais são mostrados inteiros
 * (`Fit`) sobre um fundo suave da própria capa.
 */
@Composable
internal fun WatchNextArtworkImage(
    imageRequest: ImageRequest,
    contentDescription: String,
    isLandscapeSlot: Boolean,
    onError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isPortraitArtwork by remember(imageRequest.data) { mutableStateOf(false) }
    val painter = rememberAsyncImagePainter(
        model = imageRequest,
        onSuccess = { state ->
            val img = state.result.image
            val w = img.width
            val h = img.height
            isPortraitArtwork = isLandscapeSlot && w > 0 && h > 0 && h > w
        },
        onError = { onError() },
    )
    if (isPortraitArtwork) {
        Box(modifier = modifier) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.28f,
                modifier = Modifier.fillMaxSize(),
            )
            Image(
                painter = painter,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        Image(
            painter = painter,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}

/**
 * Ícone circular de serviço para os cabeçalhos das prateleiras de «Continuar a Ver».
 * Se a app não estiver instalada na TV (ex.: prateleira Simkl) ou falhar a descodificação,
 * apresenta automaticamente um emblema limpo com a inicial da app em vez de um círculo vazio.
 */
@Composable
internal fun WatchNextServiceHeaderIcon(
    shelf: WatchNextServiceShelf,
    sizeDp: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    var iconLoadFailed by remember(shelf.packageName, shelf.activityName) { mutableStateOf(false) }
    val sizePx = (sizeDp.value * 2.5f).toInt().coerceAtLeast(48)
    val serviceIconReq = remember(shelf.packageName, shelf.activityName, sizePx) {
        io.pureg.launcher.feature.apps.AppIconRequest(
            packageName = shelf.packageName,
            activityName = shelf.activityName,
            preferBanner = false,
            padNonAdaptiveIcon = true,
            targetWidthPx = sizePx,
            targetHeightPx = sizePx,
            preferRgb565 = false,
        )
    }
    if (iconLoadFailed || shelf.packageName.isBlank()) {
        val initial = shelf.appLabel.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
        Box(
            modifier = modifier
                .size(sizeDp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = if (scheme.profile.isNothing) scheme.headlineFont else scheme.displayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = (sizeDp.value * 0.50f).sp,
                ),
                color = scheme.onPrimaryContainer,
                maxLines = 1,
            )
        }
    } else {
        AsyncImage(
            model = serviceIconReq,
            contentDescription = shelf.appLabel,
            contentScale = ContentScale.Crop,
            onError = { iconLoadFailed = true },
            modifier = modifier
                .size(sizeDp)
                .clip(androidx.compose.foundation.shape.CircleShape),
        )
    }
}
