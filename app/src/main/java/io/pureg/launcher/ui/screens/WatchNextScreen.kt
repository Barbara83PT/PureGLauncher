package io.pureg.launcher.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground
import io.pureg.launcher.ui.theme.prismaGlassBrush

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
    var enrichedPosterUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    // Dono do requester de descida da TopBar (WatchNext): PRIMEIRO item visível da
    // grelha ativa. Um único estado partilhado mantém as grelhas dos vários perfis
    // sincronizadas; after scroll, o item 0 pode sair da composição e perder o foco.
    val watchNextGridState = rememberLazyGridState()
    val firstVisibleWatchNextIndex by remember(watchNextGridState) {
        derivedStateOf { watchNextGridState.firstVisibleItemIndex }
    }

    LaunchedEffect(
        cardFormat,
        shelves,
        uiState.continueWatchingItems,
        uiState.tmdbReadAccessToken,
        uiState.tmdbEnrichmentEnabled,
    ) {
        if (cardFormat != WatchNextCardFormat.POSTER) return@LaunchedEffect
        val initialMap = mutableMapOf<String, String>()
        initialMap.putAll(enrichedPosterUrls)
        val allPrograms = shelves.flatMap { it.items }
        allPrograms.forEach { prog ->
            val matched = uiState.continueWatchingItems.firstOrNull { item ->
                item.id == prog.id ||
                    (item.packageName == prog.packageName && item.title == prog.title)
            }
            val knownPoster = matched?.posterUrl?.takeIf { it.isNotBlank() }
            if (knownPoster != null) {
                initialMap[prog.id] = knownPoster
            }
        }
        if (initialMap.size != enrichedPosterUrls.size) {
            enrichedPosterUrls = initialMap.toMap()
        }
        if (uiState.tmdbEnrichmentEnabled && uiState.tmdbReadAccessToken.isNotBlank()) {
            var pendingBatchCount = 0
            allPrograms.take(18).forEach { prog ->
                if (initialMap.containsKey(prog.id)) return@forEach
                val base = uiState.continueWatchingItems.firstOrNull { item ->
                    item.id == prog.id ||
                        (item.packageName == prog.packageName && item.title == prog.title)
                } ?: prog.toContinueWatchingItem()
                val enriched = runSuspendCatching { onEnrichContinueWatching(base) }.getOrNull()
                val resolvedPoster = enriched?.posterUrl?.takeIf { it.isNotBlank() }
                if (resolvedPoster != null) {
                    initialMap[prog.id] = resolvedPoster
                    pendingBatchCount += 1
                    // Atualiza em lotes (a cada 6 capas) para evitar até 18 recomposições completas ([ALTO-09]).
                    if (pendingBatchCount >= 6) {
                        enrichedPosterUrls = initialMap.toMap()
                        pendingBatchCount = 0
                    }
                }
            }
            if (pendingBatchCount > 0) {
                enrichedPosterUrls = initialMap.toMap()
            }
        }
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
    val isOledOpaque = scheme.profile == PureGDesignProfile.MATERIAL_OLED
    val isDarkCinemaBackdrop = showHero && shelves.isNotEmpty() && !isOledOpaque && !scheme.isDay

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (isOledOpaque) {
                    Modifier.background(scheme.surfaceDim)
                } else {
                    Modifier
                },
            )
            .then(
                if (scheme.profile == PureGDesignProfile.NOTHING_DOT && shelves.isEmpty()) {
                    Modifier.nothingDotMatrixBackground(scheme)
                } else {
                    Modifier
                },
            ),
    ) {
        if (shelves.isNotEmpty() && !isOledOpaque) {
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .background(scheme.sheetSurface, CircleShape)
                        .border(1.dp, scheme.sheetBorder, CircleShape)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (scheme.profile.isNothing) stringResource(R.string.watch_next_title).uppercase() else stringResource(R.string.watch_next_title),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = scheme.displayFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 24.sp,
                        ),
                        color = scheme.onSurface,
                    )
                }

                val canTriggerPermissionGrant = watchNext.needsPermissionPrompt &&
                    (watchNext.canRequestRuntimePermission || uiState.debloatCapability.isCompanionReady)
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

                    if (shelves.isNotEmpty()) {
                        val nextFormat = if (cardFormat == WatchNextCardFormat.LANDSCAPE) {
                            WatchNextCardFormat.POSTER
                        } else {
                            WatchNextCardFormat.LANDSCAPE
                        }
                        val formatLabel = if (cardFormat == WatchNextCardFormat.LANDSCAPE) {
                            stringResource(R.string.settings_watch_next_card_format_landscape)
                        } else {
                            stringResource(R.string.settings_watch_next_card_format_poster)
                        }
                        WatchNextActionPillButton(
                            label = formatLabel,
                            icon = Icons.Rounded.Menu,
                            highlighted = false,
                            darkCinemaAdapted = isDarkCinemaBackdrop,
                            onClick = { onCardFormatChange(nextFormat) },
                            modifier = headerActionNavModifier.then(
                                if (!canTriggerPermissionGrant && topActionsFocusRequester != null) {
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
                            if (!canTriggerPermissionGrant && shelves.isEmpty() && topActionsFocusRequester != null) {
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
                val previewPlayFocusRequester = remember { FocusRequester() }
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
                val playCallback: (ContinueWatchingItem) -> Unit = { item ->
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

                when (scheme.profile) {
                    PureGDesignProfile.MATERIAL_EXPRESSIVE -> {
                        // Expressive: Destaque Central (3 colunas Anterior | Em Foco | Seguinte) + contador
                        // Dono do hero: sempre o controlo primário visível do ramo (centro/play).
                        // firstContent (TopBar) tem prioridade; previewPlay é o dono local
                        // quando o requester externo não chega — nunca fica sem alvo montado.
                        val heroCenterFocusRequester = firstContentFocusRequester ?: previewPlayFocusRequester
                        val prevFocusRequester = remember { FocusRequester() }
                        val nextFocusRequester = remember { FocusRequester() }
                        val prevIndex = if (flatQueueEntries.size > 1) {
                            (activeQueueIndex - 1 + flatQueueEntries.size) % flatQueueEntries.size
                        } else null
                        val nextIndex = if (flatQueueEntries.size > 2) {
                            (activeQueueIndex + 1) % flatQueueEntries.size
                        } else if (flatQueueEntries.size == 2) {
                            (activeQueueIndex + 1) % flatQueueEntries.size
                        } else null
                        val activeEntry = activeQueueEntry
                        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
                        val cardShape = RoundedCornerShape(scheme.cardRadius)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(start = 48.dp, end = 48.dp, top = 4.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (prevIndex != null) {
                                    val (prevShelf, prevProgram) = flatQueueEntries[prevIndex]
                                    WatchNextExpressiveSideCard(
                                        badge = "${stringResource(R.string.watch_next_previous_badge).uppercase()} · ${prevShelf.appLabel.uppercase()}",
                                        item = prevProgram,
                                        containerColor = scheme.secondaryContainer,
                                        contentColor = scheme.onSecondaryContainer,
                                        scheme = scheme,
                                        ultraLight = ultraLight,
                                        onClick = {
                                            activeQueueIndex = prevIndex
                                            focusedProgram = prevProgram
                                        },
                                        modifier = Modifier
                                            .weight(0.25f)
                                            .focusRequester(prevFocusRequester)
                                            .focusProperties {
                                                up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                                applyHorizontalFocus(
                                                    layoutDirection = layoutDirection,
                                                    end = heroCenterFocusRequester,
                                                )
                                            },
                                    )
                                }

                                // Cartão Central "Em Foco" (tertiaryContainer + borda onTertiaryContainer)
                                val focusCardShape = RoundedCornerShape(scheme.cardRadius)
                                val centerLabel = activeEntry?.first?.appLabel.orEmpty()
                                val centerProg = activeEntry?.second
                                val centerSub = centerProg?.let { buildItemMetadataSubtitle(it) }
                                Surface(
                                    onClick = { previewItem?.let(playCallback) ?: centerProg?.let(onOpenProgram) },
                                    modifier = Modifier
                                        .weight(0.50f)
                                        .fillMaxHeight(0.84f)
                                        .focusRequester(heroCenterFocusRequester)
                                        .focusProperties {
                                            up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                            applyHorizontalFocus(
                                                layoutDirection = layoutDirection,
                                                start = if (prevIndex != null) prevFocusRequester else null,
                                                end = if (nextIndex != null) nextFocusRequester else null,
                                            )
                                        },
                                    shape = ClickableSurfaceDefaults.shape(shape = focusCardShape),
                                    colors = ClickableSurfaceDefaults.colors(
                                        containerColor = scheme.tertiaryContainer,
                                        contentColor = scheme.onTertiaryContainer,
                                        focusedContainerColor = scheme.itemFocusedBg,
                                        focusedContentColor = scheme.itemFocusedText,
                                    ),
                                    border = ClickableSurfaceDefaults.border(
                                        border = Border(
                                            border = BorderStroke(1.5.dp, scheme.onTertiaryContainer.copy(alpha = 0.65f)),
                                            shape = focusCardShape,
                                        ),
                                        focusedBorder = Border(
                                            border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                                            shape = focusCardShape,
                                        ),
                                    ),
                                    scale = ClickableSurfaceDefaults.scale(
                                        focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
                                    ),
                                ) {
                                    var centerFocused by remember { mutableStateOf(false) }
                                    val cText = if (centerFocused) scheme.itemFocusedText else scheme.onTertiaryContainer
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .onFocusChanged { centerFocused = it.isFocused }
                                            .padding(24.dp),
                                        verticalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = "${stringResource(R.string.watch_next_focused_badge).uppercase()} · ${centerLabel.uppercase()}",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = scheme.labelFont,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = if (centerFocused) scheme.itemFocusedBg else scheme.onSurface,
                                                modifier = Modifier
                                                    .background(
                                                        color = if (centerFocused) scheme.itemFocusedText else scheme.surfaceContainer,
                                                        shape = CircleShape,
                                                    )
                                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                            )
                                            if (centerProg != null && !centerProg.seasonNumber.isNullOrBlank() && !centerProg.episodeNumber.isNullOrBlank()) {
                                                Text(
                                                    text = stringResource(R.string.watch_next_episode_format, centerProg.seasonNumber, centerProg.episodeNumber),
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontFamily = scheme.labelFont,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                    color = cText.copy(alpha = 0.85f),
                                                )
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = previewItem?.title ?: centerProg?.title.orEmpty(),
                                                style = MaterialTheme.typography.displaySmall.copy(
                                                    fontFamily = scheme.displayFont,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 32.sp,
                                                    lineHeight = 36.sp,
                                                ),
                                                color = cText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val descText = previewItem?.overview?.takeIf { it.isNotBlank() } ?: centerSub
                                            if (!descText.isNullOrBlank()) {
                                                Text(
                                                    text = descText,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                                                    color = cText.copy(alpha = 0.86f),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .background(
                                                        color = if (centerFocused) scheme.itemFocusedText else scheme.onTertiaryContainer,
                                                        shape = CircleShape,
                                                    )
                                                    .padding(horizontal = 20.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = null,
                                                    tint = if (centerFocused) scheme.itemFocusedBg else scheme.tertiaryContainer,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Text(
                                                    text = stringResource(R.string.watch_next_resume_button),
                                                    style = MaterialTheme.typography.labelLarge.copy(
                                                        fontFamily = scheme.labelFont,
                                                        fontWeight = FontWeight.Bold,
                                                    ),
                                                    color = if (centerFocused) scheme.itemFocusedBg else scheme.tertiaryContainer,
                                                )
                                            }
                                            Text(
                                                text = "${activeQueueIndex + 1} / ${flatQueueEntries.size}",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = scheme.labelFont,
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                                color = cText,
                                            )
                                        }
                                    }
                                }

                                if (nextIndex != null && flatQueueEntries.size > 1) {
                                    val (nextShelf, nextProgram) = flatQueueEntries[nextIndex]
                                    WatchNextExpressiveSideCard(
                                        badge = "${stringResource(R.string.watch_next_next_badge).uppercase()} · ${nextShelf.appLabel.uppercase()}",
                                        item = nextProgram,
                                        containerColor = scheme.primaryContainer,
                                        contentColor = scheme.onPrimaryContainer,
                                        scheme = scheme,
                                        ultraLight = ultraLight,
                                        onClick = {
                                            activeQueueIndex = nextIndex
                                            focusedProgram = nextProgram
                                        },
                                        modifier = Modifier
                                            .weight(0.25f)
                                            .focusRequester(nextFocusRequester)
                                            .focusProperties {
                                                up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                                applyHorizontalFocus(
                                                    layoutDirection = layoutDirection,
                                                    start = heroCenterFocusRequester,
                                                )
                                            },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (flatQueueEntries.size == 1) {
                                        stringResource(R.string.watch_next_queue_count_one)
                                    } else {
                                        stringResource(R.string.watch_next_queue_count_other, flatQueueEntries.size)
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = scheme.labelFont,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = scheme.onSurface,
                                    modifier = Modifier
                                        .background(scheme.surfaceContainer, RoundedCornerShape(scheme.pillRadius))
                                        .border(1.dp, scheme.outlineVariant, RoundedCornerShape(scheme.pillRadius))
                                        .padding(horizontal = 18.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    PureGDesignProfile.MATERIAL_OLED -> {
                        // OLED: Foco Único minimalista (Chevron < | Cartão Split Contrastado | Chevron > + Pontos)
                        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 22.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Idem no ramo OLED: dono = botão Play visível do hero.
                                val heroPlayRequester = firstContentFocusRequester ?: previewPlayFocusRequester
                                val prevFocus = remember { FocusRequester() }
                                val nextFocus = remember { FocusRequester() }
                                if (flatQueueEntries.size > 1) {
                                    WatchNextOledChevronButton(
                                        isPrevious = true,
                                        scheme = scheme,
                                        ultraLight = ultraLight,
                                        onClick = {
                                            val nextIdx = (activeQueueIndex - 1 + flatQueueEntries.size) % flatQueueEntries.size
                                            activeQueueIndex = nextIdx
                                            focusedProgram = flatQueueEntries[nextIdx].second
                                        },
                                        modifier = Modifier
                                            .focusRequester(prevFocus)
                                            .focusProperties {
                                                up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                                applyHorizontalFocus(layoutDirection, end = if (previewItem != null) heroPlayRequester else null)
                                            },
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .widthIn(max = 880.dp)
                                        .fillMaxHeight(),
                                ) {
                                    ContinueWatchingHeroInfoBlock(
                                        item = previewItem,
                                        visible = previewItem != null,
                                        useSplitCard = true,
                                        splitPreviewImageUrl = previewCardImageUrl,
                                        playFocusRequester = heroPlayRequester,
                                        backToQueueFocusRequester = if (flatQueueEntries.size > 1) prevFocus else null,
                                        upFocusRequester = topActionsFocusRequester ?: topBarFocusRequester,
                                        onPlayClick = playCallback,
                                        cardBgColor = scheme.surfaceContainerLowest,
                                        cardBorderColor = scheme.outlineVariant.copy(alpha = 0.72f),
                                        headlineColor = scheme.onSurface,
                                        subtitleColor = scheme.onSurfaceVariant,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                if (flatQueueEntries.size > 1) {
                                    WatchNextOledChevronButton(
                                        isPrevious = false,
                                        scheme = scheme,
                                        ultraLight = ultraLight,
                                        onClick = {
                                            val nextIdx = (activeQueueIndex + 1) % flatQueueEntries.size
                                            activeQueueIndex = nextIdx
                                            focusedProgram = flatQueueEntries[nextIdx].second
                                        },
                                        modifier = Modifier
                                            .focusRequester(nextFocus)
                                            .focusProperties {
                                                up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                                applyHorizontalFocus(layoutDirection, start = if (previewItem != null) heroPlayRequester else null)
                                            },
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val dotCount = flatQueueEntries.size.coerceAtMost(8)
                                val activeDot = if (flatQueueEntries.size <= 8) activeQueueIndex else {
                                    ((activeQueueIndex.toFloat() / flatQueueEntries.lastIndex.coerceAtLeast(1)) * (dotCount - 1)).toInt()
                                }
                                for (d in 0 until dotCount) {
                                    val isCurrent = d == activeDot
                                    Box(
                                        modifier = Modifier
                                            .width(if (isCurrent) 28.dp else 8.dp)
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(if (isCurrent) scheme.primary else scheme.outlineVariant),
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${activeQueueIndex + 1} / ${flatQueueEntries.size}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = scheme.labelFont,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    PureGDesignProfile.GLASS_MONOCHROME -> {
                        // Glass Mono: Barra lateral de serviços à esquerda + grelha 2 colunas à direita
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(start = 48.dp, end = 48.dp, top = 4.dp, bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            val sidebarShape = RoundedCornerShape(scheme.cardRadius)
                            val gridFocus = remember { FocusRequester() }
                            Column(
                                modifier = Modifier
                                    .weight(0.26f)
                                    .fillMaxHeight()
                                    .background(scheme.sheetSurface, sidebarShape)
                                    .border(1.dp, scheme.sheetBorder, sidebarShape)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.watch_next_services_button).uppercase(),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = scheme.labelFont,
                                        letterSpacing = 1.sp,
                                    ),
                                    color = scheme.onSurfaceVariant,
                                )
                                WatchNextServiceFilterRow(
                                    label = stringResource(R.string.watch_next_all_services_count, flatQueueEntries.size),
                                    selected = selectedServicePkg == null,
                                    scheme = scheme,
                                    onClick = { selectedServicePkg = null },
                                    modifier = Modifier
                                        .focusProperties {
                                            up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                            applyHorizontalFocus(
                                                layoutDirection,
                                                end = if (filteredQueueEntries.isNotEmpty()) (firstContentFocusRequester ?: gridFocus) else null,
                                            )
                                        },
                                )
                                shelves.forEach { shelf ->
                                    WatchNextServiceFilterRow(
                                        label = "${shelf.appLabel} (${shelf.items.size})",
                                        selected = selectedServicePkg == shelf.packageName,
                                        scheme = scheme,
                                        onClick = { selectedServicePkg = shelf.packageName },
                                        modifier = Modifier.focusProperties {
                                            applyHorizontalFocus(
                                                layoutDirection,
                                                end = if (filteredQueueEntries.isNotEmpty()) (firstContentFocusRequester ?: gridFocus) else null,
                                            )
                                        },
                                    )
                                }
                            }
                            LazyVerticalGrid(
                                state = watchNextGridState,
                                columns = GridCells.Fixed(2),
                                modifier = Modifier
                                    .weight(0.74f)
                                    .fillMaxHeight(),
                                contentPadding = PaddingValues(4.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                gridItemsIndexed(
                                    items = filteredQueueEntries,
                                    key = { _, pair -> "gm:${pair.first.packageName}:${pair.second.id}" },
                                    contentType = { _, _ -> "watch_next_card" },
                                ) { idx, (shelf, program) ->
                                    WatchNextPanoramicCard(
                                        item = program,
                                        shelf = shelf,
                                        cardFormat = cardFormat,
                                        overridePosterUrl = if (cardFormat == WatchNextCardFormat.POSTER) enrichedPosterUrls[program.id] else null,
                                        isActiveQueueSelection = focusedProgram?.id == program.id,
                                        useSchemeSurface = true,
                                        onClick = { onOpenProgram(program) },
                                        surfaceModifier = Modifier
                                            .then(if (idx == firstVisibleWatchNextIndex && firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                                            .then(if (idx == 0) Modifier.focusRequester(gridFocus) else Modifier)
                                            .onFocusChanged { if (it.isFocused) focusedProgram = program }
                                            .focusProperties {
                                                if (idx < 2) up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                            },
                                    )
                                }
                            }
                        }
                    }

                    PureGDesignProfile.GLASS_CRISTAL -> {
                        // Glass Cristal: Artwork em cima + Bottom Sheet cristalina com grelha 2 colunas em baixo
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 0.dp),
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Spacer(modifier = Modifier.weight(0.24f))
                            val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.76f)
                                    .background(scheme.sheetSurface, sheetShape)
                                    .border(1.dp, scheme.sheetBorder, sheetShape)
                                    .padding(horizontal = 24.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(48.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(scheme.onSurface.copy(alpha = 0.36f))
                                        .align(Alignment.CenterHorizontally),
                                )
                                val featuredProg = activeQueueEntry?.second
                                val featuredApp = activeQueueEntry?.first?.appLabel.orEmpty()
                                val featuredEp = if (featuredProg != null && !featuredProg.seasonNumber.isNullOrBlank() && !featuredProg.episodeNumber.isNullOrBlank()) {
                                    " · ${stringResource(R.string.watch_next_episode_format, featuredProg.seasonNumber, featuredProg.episodeNumber)}"
                                } else ""
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "${stringResource(R.string.watch_next_featured_badge).uppercase()} · $featuredApp$featuredEp",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = scheme.labelFont,
                                                letterSpacing = 0.8.sp,
                                            ),
                                            color = scheme.primary,
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = previewItem?.title ?: featuredProg?.title.orEmpty(),
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontFamily = scheme.displayFont,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    WatchNextActionPillButton(
                                        label = stringResource(R.string.watch_next_resume_button),
                                        icon = Icons.Rounded.PlayArrow,
                                        highlighted = true,
                                        onClick = { previewItem?.let(playCallback) },
                                        modifier = Modifier
                                            .focusRequester(previewPlayFocusRequester)
                                            .focusProperties {
                                                up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                            },
                                    )
                                }
                                LazyVerticalGrid(
                                    state = watchNextGridState,
                                    columns = GridCells.Fixed(2),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    gridItemsIndexed(
                                        items = flatQueueEntries,
                                        key = { _, pair -> "gc:${pair.first.packageName}:${pair.second.id}" },
                                        contentType = { _, _ -> "watch_next_card" },
                                    ) { idx, (shelf, program) ->
                                        WatchNextPanoramicCard(
                                            item = program,
                                            shelf = shelf,
                                            cardFormat = cardFormat,
                                            overridePosterUrl = if (cardFormat == WatchNextCardFormat.POSTER) enrichedPosterUrls[program.id] else null,
                                            isActiveQueueSelection = idx == activeQueueIndex,
                                            useSchemeSurface = true,
                                            onClick = { onOpenProgram(program) },
                                            surfaceModifier = Modifier
                                                .then(if (idx == firstVisibleWatchNextIndex && firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                                                .onFocusChanged {
                                                    if (it.isFocused) {
                                                        activeQueueIndex = idx
                                                        focusedProgram = program
                                                    }
                                                }
                                                .focusProperties {
                                                    if (idx < 2) up = previewPlayFocusRequester
                                                },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    PureGDesignProfile.GLASS_PRISMA -> {
                        // Glass Prisma: Painel em L (Hero 66% + Filtros & Estado 34% no topo; grelha 2 colunas em baixo)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(start = 48.dp, end = 48.dp, top = 4.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.58f),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                val prismaShape = RoundedCornerShape(scheme.cardRadius)
                                Box(
                                    modifier = Modifier
                                        .weight(0.66f)
                                        .fillMaxHeight()
                                        .border(1.2.dp, prismaGlassBrush(scheme.isDay), prismaShape),
                                ) {
                                    ContinueWatchingHeroInfoBlock(
                                        item = previewItem,
                                        visible = previewItem != null,
                                        useSplitCard = true,
                                        splitPreviewImageUrl = previewCardImageUrl,
                                        playFocusRequester = previewPlayFocusRequester,
                                        upFocusRequester = topActionsFocusRequester ?: topBarFocusRequester,
                                        onPlayClick = playCallback,
                                        cardBgColor = scheme.sheetSurface,
                                        cardBorderColor = Color.Transparent,
                                        headlineColor = scheme.onSurface,
                                        subtitleColor = scheme.onSurfaceVariant,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(0.34f)
                                        .fillMaxHeight()
                                        .background(scheme.sheetSurface, prismaShape)
                                        .border(1.2.dp, prismaGlassBrush(scheme.isDay), prismaShape)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.watch_next_filters_status_title),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = scheme.headlineFont,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = scheme.onSurface,
                                        )
                                        Text(
                                            text = stringResource(R.string.watch_next_items_count, flatQueueEntries.size),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                                            color = scheme.primary,
                                        )
                                    }
                                    WatchNextServiceFilterRow(
                                        label = stringResource(R.string.watch_next_all_services),
                                        selected = selectedServicePkg == null,
                                        scheme = scheme,
                                        onClick = { selectedServicePkg = null },
                                        modifier = Modifier.focusProperties {
                                            up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                        },
                                    )
                                    shelves.take(4).forEach { shelf ->
                                        WatchNextServiceFilterRow(
                                            label = "${shelf.appLabel} (${shelf.items.size})",
                                            selected = selectedServicePkg == shelf.packageName,
                                            scheme = scheme,
                                            onClick = { selectedServicePkg = shelf.packageName },
                                        )
                                    }
                                }
                            }
                            LazyVerticalGrid(
                                state = watchNextGridState,
                                columns = GridCells.Fixed(2),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.42f),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                gridItemsIndexed(
                                    items = filteredQueueEntries,
                                    key = { _, pair -> "gp:${pair.first.packageName}:${pair.second.id}" },
                                    contentType = { _, _ -> "watch_next_card" },
                                ) { idx, (shelf, program) ->
                                    WatchNextPanoramicCard(
                                        item = program,
                                        shelf = shelf,
                                        cardFormat = cardFormat,
                                        overridePosterUrl = if (cardFormat == WatchNextCardFormat.POSTER) enrichedPosterUrls[program.id] else null,
                                        isActiveQueueSelection = focusedProgram?.id == program.id,
                                        useSchemeSurface = true,
                                        onClick = { onOpenProgram(program) },
                                        surfaceModifier = Modifier
                                            .then(if (idx == firstVisibleWatchNextIndex && firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                                            .onFocusChanged { if (it.isFocused) focusedProgram = program }
                                            .focusProperties {
                                                if (idx < 2) {
                                                    up = if (previewItem != null) {
                                                        previewPlayFocusRequester
                                                    } else {
                                                        topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                                    }
                                                }
                                            },
                                    )
                                }
                            }
                        }
                    }

                    PureGDesignProfile.NOTHING_DOT -> {
                        // Nothing Dot: Consola Dot-Matrix 2×2 com barra segmentada de 6 blocos
                        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
                        LazyVerticalGrid(
                            state = watchNextGridState,
                            columns = GridCells.Fixed(2),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .nothingDotMatrixBackground(scheme)
                                .padding(horizontal = 48.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            gridItemsIndexed(
                                items = flatQueueEntries,
                                key = { _, pair -> "nd:${pair.first.packageName}:${pair.second.id}" },
                                contentType = { _, _ -> "nothing_dot_card" },
                            ) { idx, (shelf, program) ->
                                WatchNextNothingDotCard(
                                    item = program,
                                    shelf = shelf,
                                    isSelected = idx == activeQueueIndex,
                                    scheme = scheme,
                                    ultraLight = ultraLight,
                                    onClick = { onOpenProgram(program) },
                                    modifier = Modifier
                                        .then(if (idx == firstVisibleWatchNextIndex && firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                                        .onFocusChanged {
                                            if (it.isFocused) {
                                                activeQueueIndex = idx
                                                focusedProgram = program
                                            }
                                        }
                                        .focusProperties {
                                            if (idx < 2) up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                        },
                                )
                            }
                        }
                    }

                    PureGDesignProfile.NOTHING_MONO -> {
                        // Nothing Mono: 2 Colunas P&B Puras com inversão nítida ao focar
                        val cols = flatQueueEntries.size.coerceIn(1, 2)
                        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
                        LazyVerticalGrid(
                            state = watchNextGridState,
                            columns = GridCells.Fixed(cols),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 48.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            gridItemsIndexed(
                                items = flatQueueEntries,
                                key = { _, pair -> "nm:${pair.first.packageName}:${pair.second.id}" },
                                contentType = { _, _ -> "nothing_mono_card" },
                            ) { idx, (shelf, program) ->
                                WatchNextNothingMonoCard(
                                    item = program,
                                    shelf = shelf,
                                    isSelected = idx == activeQueueIndex,
                                    scheme = scheme,
                                    ultraLight = ultraLight,
                                    onClick = { onOpenProgram(program) },
                                    modifier = Modifier
                                        .then(if (idx == firstVisibleWatchNextIndex && firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                                        .onFocusChanged {
                                            if (it.isFocused) {
                                                activeQueueIndex = idx
                                                focusedProgram = program
                                            }
                                        }
                                        .focusProperties {
                                            if (idx < cols) up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                        },
                                )
                            }
                        }
                    }

                    PureGDesignProfile.NOTHING_GLYPH -> {
                        // Nothing Glyph: Bento 50/50 — Destaque à esquerda + Anéis circulares Glyph à direita
                        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
                        val heroProg = activeQueueEntry?.second
                        val heroShelf = activeQueueEntry?.first
                        val heroPct = ((heroProg?.progressFraction ?: 0f).coerceIn(0f, 1f) * 100).toInt()
                        val cardShape = RoundedCornerShape(scheme.cardRadius)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(start = 48.dp, end = 48.dp, top = 6.dp, bottom = 22.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            // Coluna esquerda: Bento Hero Glyph com anel circular e CTA RETOMAR
                            Surface(
                                onClick = { previewItem?.let(playCallback) ?: heroProg?.let(onOpenProgram) },
                                modifier = Modifier
                                    .weight(0.50f)
                                    .fillMaxHeight()
                                    .focusRequester(previewPlayFocusRequester)
                                    .focusProperties {
                                        up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                        applyHorizontalFocus(
                                            layoutDirection = layoutDirection,
                                            end = activeQueueRequester,
                                        )
                                    },
                                shape = ClickableSurfaceDefaults.shape(shape = cardShape),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = scheme.sheetSurface,
                                    contentColor = scheme.onSurface,
                                    focusedContainerColor = scheme.sheetSurface,
                                    focusedContentColor = scheme.onSurface,
                                ),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border(
                                        border = BorderStroke(1.dp, scheme.onSurface.copy(alpha = 0.45f)),
                                        shape = cardShape,
                                    ),
                                    focusedBorder = Border(
                                        border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                                        shape = cardShape,
                                    ),
                                ),
                                scale = ClickableSurfaceDefaults.scale(
                                    focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        val headerMeta = buildString {
                                            append((heroShelf?.appLabel ?: "").uppercase())
                                            if (heroProg != null && !heroProg.seasonNumber.isNullOrBlank() && !heroProg.episodeNumber.isNullOrBlank()) {
                                                append(" · ")
                                                append(stringResource(R.string.watch_next_episode_format, heroProg.seasonNumber, heroProg.episodeNumber))
                                            }
                                        }
                                        Text(
                                            text = headerMeta,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = scheme.labelFont,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = scheme.onSurface,
                                        )
                                        GlyphCircularProgressRing(
                                            progress = heroProg?.progressFraction ?: 0f,
                                            sizeDp = 48.dp,
                                            activeColor = scheme.onSurface,
                                            trackColor = scheme.outlineVariant,
                                        )
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = previewItem?.title ?: heroProg?.title.orEmpty(),
                                            style = MaterialTheme.typography.headlineLarge.copy(
                                                fontFamily = scheme.headlineFont,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 30.sp,
                                                lineHeight = 36.sp,
                                            ),
                                            color = scheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val heroMeta = heroProg?.let { buildItemMetadataSubtitle(it) } ?: previewItem?.overview
                                        if (!heroMeta.isNullOrBlank()) {
                                            Text(
                                                text = heroMeta,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                                                color = scheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "$heroPct%",
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontFamily = scheme.displayFont,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = scheme.onSurface,
                                        )
                                        Text(
                                            text = stringResource(R.string.watch_next_resume_button).uppercase(),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = scheme.labelFont,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = scheme.onActiveAccent,
                                            modifier = Modifier
                                                .background(scheme.activeAccent, CircleShape)
                                                .padding(horizontal = 20.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }

                            // Coluna direita: Fila compacta com anéis Glyph por item
                            LazyColumn(
                                modifier = Modifier
                                    .weight(0.50f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(
                                    items = flatQueueEntries,
                                    key = { _, pair -> "ng:${pair.first.packageName}:${pair.second.id}" },
                                    contentType = { _, _ -> "nothing_glyph_row" },
                                ) { idx, (shelf, program) ->
                                    val rowFocusReq = queueFocusRequesters[idx]
                                    WatchNextGlyphQueueCard(
                                        item = program,
                                        shelf = shelf,
                                        isSelected = idx == activeQueueIndex,
                                        scheme = scheme,
                                        ultraLight = ultraLight,
                                        onClick = { onOpenProgram(program) },
                                        modifier = Modifier
                                            .focusRequester(rowFocusReq)
                                            .then(if (idx == firstVisibleWatchNextIndex && firstContentFocusRequester != null) Modifier.focusRequester(firstContentFocusRequester) else Modifier)
                                            .onFocusChanged {
                                                if (it.isFocused) {
                                                    activeQueueIndex = idx
                                                    focusedProgram = program
                                                }
                                            }
                                            .focusProperties {
                                                if (idx == 0) up = topActionsFocusRequester ?: topBarFocusRequester ?: FocusRequester.Default
                                                applyHorizontalFocus(
                                                    layoutDirection = layoutDirection,
                                                    start = previewPlayFocusRequester,
                                                )
                                            },
                                    )
                                }
                            }
                        }
                    }

                    PureGDesignProfile.MATERIAL_TONAL -> {
                        // Material Tonal: Cinema Spotlight no topo + grelha larga 2 colunas "Na tua fila" em baixo
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.52f),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                ContinueWatchingHeroInfoBlock(
                                    item = previewItem,
                                    visible = previewItem != null,
                                    useSplitCard = false,
                                    playFocusRequester = previewPlayFocusRequester,
                                    backToQueueFocusRequester = activeQueueRequester,
                                    upFocusRequester = topActionsFocusRequester ?: topBarFocusRequester,
                                    onPlayClick = playCallback,
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.48f)
                                    .padding(horizontal = 48.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.watch_next_queue_title),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = scheme.headlineFont,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = scheme.onSurface,
                                    )
                                    Text(
                                        text = if (flatQueueEntries.size == 1) {
                                            stringResource(R.string.watch_next_queue_count_one)
                                        } else {
                                            stringResource(R.string.watch_next_queue_count_other, flatQueueEntries.size)
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = scheme.labelFont,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = scheme.primary,
                                    )
                                }

                                LazyVerticalGrid(
                                    state = watchNextGridState,
                                    columns = GridCells.Fixed(2),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    gridItemsIndexed(
                                        items = flatQueueEntries,
                                        key = { _, pair -> "mt:${pair.first.packageName}:${pair.second.id}" },
                                        contentType = { _, _ -> "watch_next_card" },
                                    ) { idx, (shelf, program) ->
                                        val rowFocusReq = queueFocusRequesters[idx]
                                        WatchNextPanoramicCard(
                                            item = program,
                                            shelf = shelf,
                                            cardFormat = cardFormat,
                                            overridePosterUrl = if (cardFormat == WatchNextCardFormat.POSTER) enrichedPosterUrls[program.id] else null,
                                            isActiveQueueSelection = idx == activeQueueIndex,
                                            useSchemeSurface = true,
                                            onClick = { onOpenProgram(program) },
                                            surfaceModifier = Modifier
                                                .focusRequester(rowFocusReq)
                                                .then(
                                                    if (idx == firstVisibleWatchNextIndex && firstContentFocusRequester != null) {
                                                        Modifier.focusRequester(firstContentFocusRequester)
                                                    } else {
                                                        Modifier
                                                    },
                                                )
                                                .onFocusChanged {
                                                    if (it.isFocused) {
                                                        activeQueueIndex = idx
                                                        focusedProgram = program
                                                    }
                                                }
                                                .focusProperties {
                                                    if (idx < 2) up = previewPlayFocusRequester
                                                },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            watchNext.accessRestricted -> {
                Box(modifier = Modifier.padding(horizontal = 48.dp)) {
                    WatchNextRestrictedStateCard(
                        isStandardOemRestricted = !uiState.debloatCapability.isCompanionReady &&
                            watchNext.isOemPermissionRestricted,
                        onConfigureServices = onOpenServicesSettings,
                    )
                }
            }

            watchNext.needsPermissionPrompt -> {
                Box(modifier = Modifier.padding(horizontal = 48.dp)) {
                    WatchNextPermissionCard(
                        canOpenAppSettings = watchNext.canRequestRuntimePermission,
                        onGrantPermission = onRequestListingPermission,
                        onOpenAppSettings = onOpenAppPermissionSettings,
                        onConfigureServices = onOpenServicesSettings,
                    )
                }
            }

            else -> {
                Box(modifier = Modifier.padding(horizontal = 48.dp)) {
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
        darkCinemaAdapted && !scheme.isDay -> Color(0xB80E121C)
        else -> scheme.itemNormalBg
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

@Composable
private fun WatchNextExpressiveSideCard(
    badge: String,
    item: WatchNextProgramItem,
    containerColor: Color,
    contentColor: Color,
    scheme: PureGVisualScheme,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val sub = buildItemMetadataSubtitle(item)
    var isFocused by remember { mutableStateOf(false) }
    val fg = if (isFocused) scheme.itemFocusedText else contentColor
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxHeight(0.72f)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = containerColor,
            contentColor = contentColor,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, contentColor.copy(alpha = 0.22f)), shape = cardShape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = scheme.labelFont,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = fg.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        lineHeight = 24.sp,
                    ),
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!sub.isNullOrBlank()) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 13.sp,
                        ),
                        color = fg.copy(alpha = 0.84f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchNextOledChevronButton(
    isPrevious: Boolean,
    scheme: PureGVisualScheme,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(52.dp),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.surfaceContainerLowest,
            contentColor = if (isPrevious) scheme.onSurfaceVariant else scheme.primary,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, if (isPrevious) scheme.outlineVariant else scheme.primary),
                shape = CircleShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = CircleShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(id = R.drawable.ic_chevron_right),
                contentDescription = stringResource(
                    if (isPrevious) R.string.watch_next_previous_badge else R.string.watch_next_next_badge,
                ),
                modifier = Modifier
                    .size(26.dp)
                    .then(if (isPrevious) Modifier.rotate(180f) else Modifier),
            )
        }
    }
}

@Composable
private fun WatchNextNothingDotCard(
    item: WatchNextProgramItem,
    shelf: WatchNextServiceShelf,
    isSelected: Boolean,
    scheme: PureGVisualScheme,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val pct = ((item.progressFraction ?: 0f).coerceIn(0f, 1f) * 100).toInt()
    val filledSegments = (((item.progressFraction ?: 0f).coerceIn(0f, 1f)) * 6f).toInt().coerceIn(0, 6)
    val sub = buildItemMetadataSubtitle(item)
    val metaLine = buildString {
        append(shelf.appLabel.uppercase())
        if (!item.seasonNumber.isNullOrBlank() && !item.episodeNumber.isNullOrBlank()) {
            append(" · ")
            append(stringResource(R.string.watch_next_episode_format, item.seasonNumber, item.episodeNumber))
        }
    }
    val fg = when {
        isFocused -> scheme.itemFocusedText
        isSelected -> scheme.itemSelectedText
        else -> scheme.onSurface
    }
    val mutedFg = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.85f) else scheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(156.dp)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isSelected) scheme.itemSelectedBg else scheme.itemNormalBg,
            contentColor = fg,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = if (isSelected) scheme.selectedBorderWidth else 1.dp,
                    color = if (isSelected) scheme.itemSelectedBorder else scheme.itemNormalBorder,
                ),
                shape = cardShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = cardShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isFocused || isSelected) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(if (isFocused) scheme.itemFocusedText else scheme.error, CircleShape),
                        )
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (isFocused) scheme.itemFocusedText else if (isSelected) scheme.error else mutedFg,
                    )
                }
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = scheme.displayFont,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = fg,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        lineHeight = 24.sp,
                    ),
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!sub.isNullOrBlank()) {
                    Text(
                        text = sub.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = scheme.labelFont,
                            fontSize = 12.sp,
                        ),
                        color = mutedFg,
                        maxLines = 1,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (seg in 0 until 6) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(7.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (seg < filledSegments) {
                                        fg
                                    } else {
                                        if (isFocused) scheme.itemFocusedText.copy(alpha = 0.28f) else scheme.outlineVariant
                                    },
                                ),
                        )
                    }
                }
                if (isFocused || isSelected) {
                    Text(
                        text = stringResource(R.string.watch_next_resume_button).uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (isFocused) scheme.itemFocusedBg else scheme.surfaceDim,
                        modifier = Modifier
                            .background(fg, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchNextNothingMonoCard(
    item: WatchNextProgramItem,
    shelf: WatchNextServiceShelf,
    isSelected: Boolean,
    scheme: PureGVisualScheme,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val pct = ((item.progressFraction ?: 0f).coerceIn(0f, 1f) * 100).toInt()
    val sub = buildItemMetadataSubtitle(item)
    val metaLine = buildString {
        append(shelf.appLabel.uppercase())
        if (!item.seasonNumber.isNullOrBlank() && !item.episodeNumber.isNullOrBlank()) {
            append(" · ")
            append(stringResource(R.string.watch_next_episode_format, item.seasonNumber, item.episodeNumber))
        }
    }
    val fg = when {
        isFocused -> scheme.itemFocusedText
        isSelected -> scheme.itemSelectedText
        else -> scheme.onSurface
    }
    val mutedFg = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.85f) else scheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(152.dp)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isSelected) scheme.itemSelectedBg else scheme.itemNormalBg,
            contentColor = fg,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = if (isSelected) scheme.selectedBorderWidth else 1.dp,
                    color = if (isSelected) scheme.itemSelectedBorder else scheme.itemNormalBorder,
                ),
                shape = cardShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = cardShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = metaLine,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = scheme.labelFont,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = mutedFg,
                maxLines = 1,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        lineHeight = 25.sp,
                    ),
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!sub.isNullOrBlank()) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 13.sp,
                        ),
                        color = mutedFg,
                        maxLines = 1,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = String.format(java.util.Locale.US, "%02d%%", pct),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = scheme.displayFont,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = fg,
                )
                if (isFocused || isSelected) {
                    Text(
                        text = stringResource(R.string.watch_next_resume_button).uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = if (isFocused) scheme.itemFocusedBg else scheme.surfaceDim,
                        modifier = Modifier
                            .background(fg, CircleShape)
                            .padding(horizontal = 14.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WatchNextGlyphQueueCard(
    item: WatchNextProgramItem,
    shelf: WatchNextServiceShelf,
    isSelected: Boolean,
    scheme: PureGVisualScheme,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val pct = ((item.progressFraction ?: 0f).coerceIn(0f, 1f) * 100).toInt()
    val metaLine = buildString {
        append(shelf.appLabel.uppercase())
        if (!item.seasonNumber.isNullOrBlank() && !item.episodeNumber.isNullOrBlank()) {
            append(" · ")
            append(stringResource(R.string.watch_next_episode_format, item.seasonNumber, item.episodeNumber))
        }
    }
    val fg = when {
        isFocused -> scheme.itemFocusedText
        isSelected -> scheme.itemSelectedText
        else -> scheme.onSurface
    }
    val mutedFg = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.85f) else scheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isSelected) scheme.itemSelectedBg else scheme.itemNormalBg,
            contentColor = fg,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = if (isSelected) scheme.selectedBorderWidth else 1.dp,
                    color = if (isSelected) scheme.itemSelectedBorder else scheme.itemNormalBorder,
                ),
                shape = cardShape,
            ),
            focusedBorder = Border(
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
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = scheme.labelFont,
                        fontSize = 12.sp,
                    ),
                    color = mutedFg,
                    maxLines = 1,
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        lineHeight = 22.sp,
                    ),
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = scheme.labelFont,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = fg,
                )
                GlyphCircularProgressRing(
                    progress = item.progressFraction ?: 0f,
                    sizeDp = 38.dp,
                    activeColor = fg,
                    trackColor = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.25f) else scheme.outlineVariant,
                )
            }
        }
    }
}

@Composable
private fun GlyphCircularProgressRing(
    progress: Float,
    sizeDp: androidx.compose.ui.unit.Dp,
    activeColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val stroke = remember(density, sizeDp) {
        Stroke(
            width = with(density) { (if (sizeDp >= 44.dp) 4.dp else 3.dp).toPx() },
            cap = StrokeCap.Round,
        )
    }
    Canvas(modifier = modifier.size(sizeDp)) {
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = stroke,
        )
        if (clamped > 0f) {
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = clamped * 360f,
                useCenter = false,
                style = stroke,
            )
        }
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
        isActiveQueueSelection -> PureGTokens.SmokedGlassElevated
        else -> PureGTokens.SmokedGlassSurfaceLight
    }
    val resolvedTextPrimary = if (useSchemeSurface) scheme.onSurface else Color.White
    val resolvedTextSecondary = if (useSchemeSurface) scheme.onSurfaceVariant else PureGTokens.OnSurfaceSecondary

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
            focusedContainerColor = if (useSchemeSurface) scheme.surfaceContainerHighest else PureGTokens.SmokedGlassElevated,
            focusedContentColor = resolvedTextPrimary,
            pressedContainerColor = if (useSchemeSurface) scheme.surfaceContainerHighest else PureGTokens.SmokedGlassElevated,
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
                        else -> PureGTokens.SmokedGlassBorderSoft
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
                    .background(PureGTokens.SmokedGlassElevated),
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
                            Box(modifier = barModifier.background(PureGTokens.ActionGradient, CircleShape))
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
private fun WatchNextPosterAppFallback(
    packageName: String,
    activityName: String,
    appLabel: String,
    hasTvBanner: Boolean,
) {
    val profile = LocalPerformanceProfile.current
    var fallbackFailed by remember(packageName) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureGColors.SurfaceContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (!fallbackFailed && packageName.isNotBlank()) {
            val monochromeActive = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
                PureGTokens.activeGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE
            val request = remember(
                packageName,
                activityName,
                hasTvBanner,
                profile.preferRgb565,
                monochromeActive,
            ) {
                AppIconRequest(
                    packageName = packageName,
                    activityName = activityName,
                    preferBanner = hasTvBanner,
                    targetWidthPx = 160,
                    targetHeightPx = if (hasTvBanner) 90 else 160,
                    preferRgb565 = profile.preferRgb565,
                    padNonAdaptiveIcon = !hasTvBanner,
                    monochromeActive = monochromeActive,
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
                tint = PureGColors.Primary,
                modifier = Modifier.size(42.dp),
            )
        }
    }
}

@Composable
private fun buildItemMetadataSubtitle(item: WatchNextProgramItem): String? {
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(scheme.cardRadius),
        colors = SurfaceDefaults.colors(
            containerColor = scheme.sheetSurface,
            contentColor = scheme.onSurface,
        ),
        border = Border(BorderStroke(1.dp, scheme.sheetBorder), shape = RoundedCornerShape(scheme.cardRadius)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(
                        color = scheme.primaryContainer,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.watch_next_permission_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp,
                ),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.watch_next_permission_desc),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 14.sp,
                ),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 600.dp),
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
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
 * Estado vazio limpo com atalho direto para configurar serviços nas Definições.
 */
@Composable
private fun WatchNextEmptyStateCard(
    onConfigureServices: () -> Unit,
    upFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(scheme.cardRadius),
        colors = SurfaceDefaults.colors(
            containerColor = scheme.sheetSurface,
            contentColor = scheme.onSurface,
        ),
        border = Border(BorderStroke(1.dp, scheme.sheetBorder), shape = RoundedCornerShape(scheme.cardRadius)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(
                        color = scheme.primaryContainer,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_play_tv),
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.watch_next_empty_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp,
                ),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.watch_next_empty_desc),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 14.sp,
                ),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 580.dp),
            )

            Spacer(modifier = Modifier.height(18.dp))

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
 * Estado restrito por firmware da TV.
 */
@Composable
private fun WatchNextRestrictedStateCard(
    isStandardOemRestricted: Boolean,
    onConfigureServices: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(scheme.cardRadius),
        colors = SurfaceDefaults.colors(
            containerColor = scheme.sheetSurface,
            contentColor = scheme.onSurface,
        ),
        border = Border(BorderStroke(1.dp, scheme.sheetBorder), shape = RoundedCornerShape(scheme.cardRadius)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(
                        color = scheme.surfaceContainerHigh,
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
                    fontSize = 18.sp,
                ),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(
                    if (isStandardOemRestricted) {
                        R.string.watch_next_restricted_oem_standard_desc
                    } else {
                        R.string.watch_next_restricted_desc
                    },
                ),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 14.sp,
                ),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 600.dp),
            )

            Spacer(modifier = Modifier.height(18.dp))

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
