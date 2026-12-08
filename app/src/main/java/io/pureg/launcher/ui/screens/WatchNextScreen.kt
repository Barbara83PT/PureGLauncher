package io.pureg.launcher.ui.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import io.pureg.launcher.ui.components.expressiveFocusChrome
import kotlinx.coroutines.delay
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults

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

    val isDarkCinemaBackdrop = showHero && shelves.isNotEmpty()

    Box(modifier = modifier.fillMaxSize()) {
        if (shelves.isNotEmpty()) {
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
                Text(
                    text = stringResource(R.string.watch_next_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 28.sp,
                        shadow = PureGTokens.TextShadow,
                    ),
                    color = if (isDarkCinemaBackdrop) PureGTokens.TextOnDarkScrim else PureGTokens.WallpaperText,
                )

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
                if (showHero && activeHeroItem != null) {
                    ContinueWatchingHeroInfoBlock(
                        item = activeHeroItem,
                        visible = true,
                        onPlayClick = { item ->
                            val matchingProgram = focusedProgram
                                ?: shelves.asSequence().flatMap { it.items.asSequence() }
                                    .firstOrNull { it.id == item.id }
                            if (matchingProgram != null) {
                                onOpenProgram(matchingProgram)
                            } else {
                                onPlayContinueWatching(item)
                            }
                        },
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    itemsIndexed(
                        items = shelves,
                        key = { _, shelf -> shelf.packageName },
                    ) { shelfIndex, shelf ->
                        WatchNextServiceShelfSection(
                            shelf = shelf,
                            isFirstShelf = shelfIndex == 0,
                            cardFormat = cardFormat,
                            enrichedPosterUrls = enrichedPosterUrls,
                            isDarkCinemaBackdrop = isDarkCinemaBackdrop,
                            onOpenProgram = onOpenProgram,
                            onProgramFocused = { focusedProgram = it },
                            topBarFocusRequester = topBarFocusRequester,
                            firstCardFocusRequester = firstContentFocusRequester,
                            topActionsFocusRequester = topActionsFocusRequester,
                        )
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
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun WatchNextServiceShelfSection(
    shelf: WatchNextServiceShelf,
    isFirstShelf: Boolean,
    cardFormat: WatchNextCardFormat,
    enrichedPosterUrls: Map<String, String>,
    isDarkCinemaBackdrop: Boolean,
    onOpenProgram: (WatchNextProgramItem) -> Unit,
    onProgramFocused: (WatchNextProgramItem) -> Unit,
    modifier: Modifier = Modifier,
    topBarFocusRequester: FocusRequester? = null,
    firstCardFocusRequester: FocusRequester? = null,
    topActionsFocusRequester: FocusRequester? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        WatchNextServiceLogo(
            packageName = shelf.packageName,
            activityName = shelf.activityName,
            appLabel = shelf.appLabel,
            hasTvBanner = shelf.hasTvBanner,
            modifier = Modifier.padding(horizontal = 48.dp),
        )

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(
                items = shelf.items,
                key = { _, program -> program.id },
            ) { itemIndex, program ->
                // Regra global de CIMA: nos cartões da 1.ª prateleira sobe sempre para os botões
                // de ação do ecrã (e daí para a aba ativa "Continuar a Ver" na barra superior).
                val upTarget = when {
                    !isFirstShelf -> null
                    topActionsFocusRequester != null -> topActionsFocusRequester
                    else -> topBarFocusRequester
                }
                WatchNextPanoramicCard(
                    item = program,
                    shelf = shelf,
                    cardFormat = cardFormat,
                    overridePosterUrl = if (cardFormat == WatchNextCardFormat.POSTER) {
                        enrichedPosterUrls[program.id]
                    } else {
                        null
                    },
                    isDarkCinemaBackdrop = isDarkCinemaBackdrop,
                    onClick = { onOpenProgram(program) },
                    surfaceModifier = Modifier
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                onProgramFocused(program)
                            }
                        }
                        .then(
                            if (isFirstShelf && itemIndex == 0 && firstCardFocusRequester != null) {
                                Modifier.focusRequester(firstCardFocusRequester)
                            } else {
                                Modifier
                            },
                        )
                        .then(
                            if (upTarget != null) {
                                Modifier.focusProperties { up = upTarget }
                            } else {
                                Modifier
                            },
                        ),
                )
            }
        }
    }
}

@Composable
private fun WatchNextServiceLogo(
    packageName: String,
    activityName: String,
    appLabel: String,
    hasTvBanner: Boolean,
    modifier: Modifier = Modifier,
) {
    val profile = LocalPerformanceProfile.current
    val logoShape = RoundedCornerShape(10.dp)
    val monochromeActive = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
        PureGTokens.activeGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE
    val iconRequest = remember(
        packageName,
        activityName,
        hasTvBanner,
        profile.preferRgb565,
        monochromeActive,
    ) {
        if (hasTvBanner) {
            AppIconRequest(
                packageName = packageName,
                activityName = activityName,
                preferBanner = true,
                targetWidthPx = 160,
                targetHeightPx = 90,
                preferRgb565 = profile.preferRgb565,
                padNonAdaptiveIcon = false,
                monochromeActive = monochromeActive,
            )
        } else {
            AppIconRequest(
                packageName = packageName,
                activityName = activityName,
                preferBanner = false,
                targetWidthPx = 104,
                targetHeightPx = 104,
                preferRgb565 = false,
                padNonAdaptiveIcon = true,
                monochromeActive = monochromeActive,
            )
        }
    }

    val boxModifier = if (hasTvBanner) {
        modifier
            .width(88.dp)
            .height(50.dp)
    } else {
        modifier.size(48.dp)
    }

    Box(
        modifier = boxModifier
            .clip(logoShape)
            .background(PureGColors.SurfaceContainer)
            .border(1.dp, PureGColors.BorderSubtle, logoShape),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = iconRequest,
            contentDescription = appLabel,
            contentScale = if (hasTvBanner) ContentScale.Crop else ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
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
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val buttonShape = CircleShape
    val resolvedContainerColor = when {
        highlighted -> PureGTokens.PrimaryContainer
        darkCinemaAdapted -> Color(0xB80E121C)
        else -> PureGTokens.SurfaceElevated
    }
    val resolvedContentColor = when {
        highlighted -> PureGTokens.PrimaryFixed
        darkCinemaAdapted -> Color.White
        else -> PureGTokens.OnSurface
    }
    val resolvedBorderColor = when {
        highlighted -> PureGTokens.BorderSelected
        darkCinemaAdapted -> Color(0x3DFFFFFF)
        else -> PureGTokens.BorderSubtle
    }

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = buttonShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = resolvedContainerColor,
            contentColor = resolvedContentColor,
            focusedContainerColor = PureGTokens.FocusSurface,
            focusedContentColor = PureGTokens.FocusContent,
            pressedContainerColor = PureGTokens.FocusSurface,
            pressedContentColor = PureGTokens.FocusContent,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (highlighted) {
                Border(
                    border = BorderStroke(1.5.dp, resolvedBorderColor),
                    shape = buttonShape,
                )
            } else {
                Border(
                    border = BorderStroke(1.dp, resolvedBorderColor),
                    shape = buttonShape,
                )
            },
            focusedBorder = Border(
                border = BorderStroke(2.dp, PureGTokens.BorderFocused),
                shape = buttonShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else 1.04f,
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
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

/**
 * Cartão panorâmico 16:9 limpo:
 * - Arte oficial (ou ícone/banner do serviço como fallback quando poster_art_uri vier nulo);
 * - Barra de progresso subtil no fundo;
 * - Título + episódio/progresso fora, sem badges redundantes da plataforma.
 */
@Composable
private fun WatchNextPanoramicCard(
    item: WatchNextProgramItem,
    shelf: WatchNextServiceShelf,
    cardFormat: WatchNextCardFormat,
    overridePosterUrl: String?,
    isDarkCinemaBackdrop: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    surfaceModifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val profile = LocalPerformanceProfile.current
    val ultraLight = profile.ultraLightActive
    val isPosterMode = cardFormat == WatchNextCardFormat.POSTER
    val cardWidthDp = if (isPosterMode) 116.dp else 164.dp
    val cardHeightDp = if (isPosterMode) 174.dp else 92.dp
    val posterWidthPx = when {
        isPosterMode && ultraLight -> 200
        isPosterMode -> 280
        ultraLight -> 256
        else -> 356
    }
    val posterHeightPx = when {
        isPosterMode && ultraLight -> 300
        isPosterMode -> 420
        ultraLight -> 144
        else -> 200
    }
    val cardShape = RoundedCornerShape(14.dp)
    var isFocused by remember { mutableStateOf(false) }
    val resolvedArtworkUri = overridePosterUrl?.takeIf { it.isNotBlank() } ?: item.posterUri
    var posterLoadFailed by remember(resolvedArtworkUri) { mutableStateOf(false) }
    val serviceAccents = remember(shelf.packageName, isFocused) {
        AdaptiveAccentCache.get(shelf.packageName)
    }
    val monochromeActive = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
        PureGTokens.activeGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE

    val metadataSubtitle = buildItemMetadataSubtitle(item)

    Column(
        modifier = modifier.width(cardWidthDp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier
                .width(cardWidthDp)
                .height(cardHeightDp)
                .then(surfaceModifier)
                .onFocusChanged { isFocused = it.isFocused },
            shape = ClickableSurfaceDefaults.shape(shape = cardShape),
            colors = TvFocusDefaults.cardColors(
                containerColor = PureGColors.SurfaceContainer,
                focusedContainerColor = PureGColors.SurfaceHigh,
            ),
            border = TvFocusDefaults.expressiveCardBorder(shape = cardShape),
            scale = TvFocusDefaults.cardScale(isBanner = true),
            glow = TvFocusDefaults.cardGlow(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .expressiveFocusChrome(
                        isFocused = isFocused,
                        cornerRadius = 14.dp,
                        // Capas/backdrops mantêm a cor; apenas o anel de foco passa a
                        // monocromático no MONOCHROME_ADAPTIVE.
                        accentPrimary = if (monochromeActive) {
                            PureGTokens.OnSurface
                        } else {
                            serviceAccents.primaryColor
                        },
                        accentSecondary = if (monochromeActive) {
                            PureGTokens.OnSurfaceSecondary
                        } else {
                            serviceAccents.secondaryColor
                        },
                        drawUnfocusedHairline = true,
                    )
                    .clip(cardShape),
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

                if (item.progressFraction != null && item.progressFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.Black.copy(alpha = 0.55f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(item.progressFraction.coerceIn(0f, 1f))
                                .height(3.dp)
                                .background(PureGColors.Primary),
                        )
                    }
                }
            }
        }

        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                shadow = PureGTokens.TextShadow,
            ),
            color = when {
                isDarkCinemaBackdrop -> Color.White
                isFocused -> PureGTokens.FocusedWallpaperText
                else -> PureGTokens.WallpaperText
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        if (!metadataSubtitle.isNullOrBlank()) {
            Text(
                text = metadataSubtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    shadow = PureGTokens.TextShadow,
                ),
                color = if (isDarkCinemaBackdrop) {
                    PureGTokens.TextOnDarkScrimMuted
                } else {
                    PureGTokens.WallpaperTextMuted
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = SurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer.copy(alpha = 0.72f),
            contentColor = PureGColors.OnBackground,
        ),
        border = Border.None,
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
                        color = PureGColors.PrimaryContainer.copy(alpha = 0.45f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = PureGColors.Primary,
                    modifier = Modifier.size(28.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.watch_next_permission_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp,
                ),
                color = PureGColors.OnBackground,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.watch_next_permission_desc),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                ),
                color = PureGColors.OnSurfaceMuted,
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
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = SurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer.copy(alpha = 0.65f),
            contentColor = PureGColors.OnBackground,
        ),
        border = Border.None,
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
                        color = PureGColors.PrimaryContainer.copy(alpha = 0.40f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_play_tv),
                    contentDescription = null,
                    tint = PureGColors.Primary,
                    modifier = Modifier.size(28.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.watch_next_empty_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp,
                ),
                color = PureGColors.OnBackground,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.watch_next_empty_desc),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 14.sp,
                ),
                color = PureGColors.OnSurfaceMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 580.dp),
            )

            Spacer(modifier = Modifier.height(18.dp))

            WatchNextActionPillButton(
                label = stringResource(R.string.watch_next_configure_services),
                icon = Icons.Rounded.Settings,
                highlighted = true,
                onClick = onConfigureServices,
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
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = SurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer.copy(alpha = 0.65f),
            contentColor = PureGColors.OnBackground,
        ),
        border = Border.None,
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
                        color = PureGColors.SurfaceLow,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_play_tv),
                    contentDescription = null,
                    tint = PureGColors.Tertiary,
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
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                ),
                color = PureGColors.OnBackground,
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
                    fontSize = 14.sp,
                ),
                color = PureGColors.OnSurfaceMuted,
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = SurfaceDefaults.colors(
            containerColor = PureGTokens.SurfacePanelScrim,
            contentColor = PureGTokens.OnSurfaceSecondary,
        ),
        border = Border(
            border = BorderStroke(1.dp, PureGTokens.BorderSubtle.copy(alpha = 0.7f)),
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
                tint = PureGColors.Secondary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                ),
                color = PureGColors.OnSurfaceMuted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
