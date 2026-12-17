package io.pureg.launcher.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.AppCategory
import io.pureg.launcher.feature.apps.AppFunctionalCategory
import io.pureg.launcher.feature.apps.AppOrganizer
import io.pureg.launcher.feature.apps.AppsFilterOption
import io.pureg.launcher.feature.apps.AppsGridEntry
import io.pureg.launcher.feature.apps.AppsViewMode
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.AppTileSource
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.AppFolderContentsDialog
import io.pureg.launcher.ui.components.PureGAppFolderCard
import io.pureg.launcher.ui.components.PureGAppIconCard
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.PureGLoadingRow
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.autoSelectOnFocus
import io.pureg.launcher.ui.components.rememberFocusSelectionDebouncer
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground
import io.pureg.launcher.ui.themes.glass.GlassAppsGridContainer
import io.pureg.launcher.ui.themes.glass.GlassHiddenAppsBanner
import io.pureg.launcher.ui.themes.nothing.NothingAppsGridPanel
import io.pureg.launcher.ui.themes.nothing.NothingAppsHeaderRow

/**
 * Política pura (testável em JVM) de navegação `BACK` em [AppsScreen]:
 * fecha primeiro a vista de Aplicações Ocultas (regressando à grelha principal)
 * antes de permitir sair do ecrã de Aplicações para o Início.
 */
internal object AppsScreenBackPolicy {
    fun shouldCloseHiddenAppsOnBack(
        showHiddenApps: Boolean,
        hasOpenedFolder: Boolean,
    ): Boolean = showHiddenApps && !hasOpenedFolder
}

/**
 * Política pura (testável em JVM) de restauro de foco na grelha de Aplicações:
 * devolve o item exato se ainda existir ou o vizinho adjacente após desinstalação/ocultação,
 * além de distinguir `contentType` de pastas vs. aplicações para reutilização Compose (`PERF-12`).
 */
internal object AppsGridFocusPolicy {
    const val CONTENT_TYPE_FOLDER = "apps_folder_tile"
    const val CONTENT_TYPE_APP = "apps_app_tile"

    fun entryContentType(entry: AppsGridEntry): String = when (entry) {
        is AppsGridEntry.FolderEntry -> CONTENT_TYPE_FOLDER
        is AppsGridEntry.AppEntry -> CONTENT_TYPE_APP
    }

    fun resolveFallbackPackage(
        lastFocusedPackageName: String?,
        lastFocusedIndex: Int,
        currentPackages: List<String>,
    ): String? {
        if (currentPackages.isEmpty()) return null
        if (lastFocusedPackageName != null && lastFocusedPackageName in currentPackages) {
            return lastFocusedPackageName
        }
        if (lastFocusedPackageName == null) return null
        return currentPackages[lastFocusedIndex.coerceIn(0, currentPackages.lastIndex)]
    }
}

/**
 * Ecrã Aplicações (AppsScreen) redesenhado:
 * - Sem título grande duplicado abaixo da TopBar para ganhar espaço vertical
 * - Barra única do organizador: filtros inteligentes (sem abas vazias e com seleção automática
 *   por foco) à esquerda + 3 controlos compactos por OK à direita (Ordenação, Vista, Ocultas)
 * - Grelha mista com pastas (cartão tonal `#18202E` + grelha `2x2`) e aplicações individuais,
 *   mantendo forma/tamanho personalizados e baixo consumo de RAM (`<= 2 GB`).
 */
@Composable
fun AppsScreen(
    uiState: LauncherUiState,
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenAppMenu: (InstalledApp) -> Unit,
    onMoveAppDelta: (Int, AppsFilterOption) -> Unit,
    onFinishMoveMode: () -> Unit,
    onCycleSortOrder: () -> Unit,
    onCycleViewMode: () -> Unit,
    onUngroupFolder: (String) -> Unit,
    modifier: Modifier = Modifier,
    firstFilterFocusRequester: FocusRequester? = null,
    topBarFocusRequester: FocusRequester? = null,
    restoreItemFocusRequester: FocusRequester? = null,
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    var activeFilter by remember { mutableStateOf<AppsFilterOption>(AppsFilterOption.All) }
    var showHiddenApps by rememberSaveable { mutableStateOf(false) }
    var openedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastFocusedPackageName by rememberSaveable { mutableStateOf<String?>(null) }
    var lastFocusedIndex by rememberSaveable { mutableIntStateOf(0) }
    var pendingRestorePackage by remember { mutableStateOf<String?>(null) }
    val activeRestoreRequester = restoreItemFocusRequester ?: remember { FocusRequester() }

    BackHandler(
        enabled = AppsScreenBackPolicy.shouldCloseHiddenAppsOnBack(
            showHiddenApps = showHiddenApps,
            hasOpenedFolder = openedFolderId != null,
        ),
    ) {
        showHiddenApps = false
    }

    val normalGridState = rememberLazyGridState()
    val hiddenGridState = rememberLazyGridState()
    val selectedFilterFocusRequester = remember { FocusRequester() }
    val hiddenButtonFocusRequester = remember { FocusRequester() }
    // Linha de filtros de Aplicações: dono do requester de descida da TopBar é o
    // primeiro filtro visível (ou o selecionado); nunca depende do índice 0 desmontado.
    val filterRowState = rememberLazyListState()
    val firstVisibleFilterIndex by remember(filterRowState) {
        derivedStateOf { filterRowState.firstVisibleItemIndex }
    }

    val filterTabs = remember(uiState.allVisibleApps, uiState.appsViewMode) {
        AppOrganizer.buildFilterTabs(
            visibleApps = uiState.allVisibleApps,
            viewMode = uiState.appsViewMode,
        )
    }

    // Se a aba selecionada ficar com 0 apps (ou após troca de Vista), regressa a Todas.
    LaunchedEffect(uiState.appsViewMode, filterTabs) {
        if (filterTabs.none { it.filter == activeFilter }) {
            activeFilter = AppsFilterOption.All
        }
    }

    val gridEntries = remember(
        uiState.allVisibleApps,
        uiState.appFolders,
        activeFilter,
        uiState.appsSortOrder,
        uiState.customAppOrder,
        uiState.appLaunchCounts,
    ) {
        AppOrganizer.buildGridEntries(
            visibleApps = uiState.allVisibleApps,
            folders = uiState.appFolders,
            activeFilter = activeFilter,
            sortOrder = uiState.appsSortOrder,
            customOrder = uiState.customAppOrder,
            launchCounts = uiState.appLaunchCounts,
        )
    }

    val hiddenApps = uiState.appsByCategory[AppCategory.HIDDEN].orEmpty()
    val trackedVisiblePackages = remember(showHiddenApps, hiddenApps, gridEntries) {
        if (showHiddenApps) {
            hiddenApps.map { it.packageName }
        } else {
            gridEntries.mapNotNull { (it as? AppsGridEntry.AppEntry)?.app?.packageName }
        }
    }
    LaunchedEffect(trackedVisiblePackages) {
        val prevPkg = lastFocusedPackageName
        if (prevPkg != null && prevPkg !in trackedVisiblePackages && trackedVisiblePackages.isNotEmpty()) {
            val fallback = AppsGridFocusPolicy.resolveFallbackPackage(
                lastFocusedPackageName = prevPkg,
                lastFocusedIndex = lastFocusedIndex,
                currentPackages = trackedVisiblePackages,
            )
            lastFocusedPackageName = fallback
            pendingRestorePackage = fallback
        }
    }
    LaunchedEffect(pendingRestorePackage, trackedVisiblePackages) {
        val target = pendingRestorePackage ?: return@LaunchedEffect
        if (target in trackedVisiblePackages) {
            runCatching { activeRestoreRequester.requestFocus() }
            pendingRestorePackage = null
        }
    }
    val tileFocusModifier: (InstalledApp, Int, Modifier) -> Modifier = { app, fallbackIdx, base ->
        val restoreTarget = pendingRestorePackage ?: lastFocusedPackageName
        base
            .then(
                if (app.packageName == restoreTarget) {
                    Modifier.focusRequester(activeRestoreRequester)
                } else {
                    Modifier
                },
            )
            .onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    lastFocusedPackageName = app.packageName
                    val trackedIdx = trackedVisiblePackages.indexOf(app.packageName)
                    lastFocusedIndex = if (trackedIdx >= 0) trackedIdx else fallbackIdx.coerceAtLeast(0)
                }
            }
    }
    val moveMode = uiState.moveModeState?.takeIf { it.source == AppTileSource.APPS_GRID }

    val movedEntryIndex = moveMode?.let { active ->
        if (showHiddenApps) {
            hiddenApps.indexOfFirst { it.packageName == active.packageName }
        } else {
            gridEntries.indexOfFirst { it.stableKey == active.packageName }
        }
    } ?: -1

    LaunchedEffect(showHiddenApps, moveMode?.packageName, movedEntryIndex) {
        if (movedEntryIndex >= 0) {
            val targetGridState = if (showHiddenApps) hiddenGridState else normalGridState
            targetGridState.animateScrollToItem(movedEntryIndex)
        }
    }

    var previousShowHiddenEmpty by remember { mutableStateOf(false) }
    LaunchedEffect(showHiddenApps, hiddenApps.isEmpty()) {
        if (showHiddenApps && !hiddenApps.isEmpty()) {
            previousShowHiddenEmpty = true
        } else if (showHiddenApps && hiddenApps.isEmpty() && previousShowHiddenEmpty) {
            previousShowHiddenEmpty = false
            runCatching { hiddenButtonFocusRequester.requestFocus() }
        }
    }

    val openedFolder = remember(openedFolderId, uiState.appFolders) {
        openedFolderId?.let { id -> uiState.appFolders.firstOrNull { it.id == id } }
    }
    val openedFolderApps = remember(
        openedFolder,
        uiState.allVisibleApps,
        uiState.appsSortOrder,
        uiState.customAppOrder,
        uiState.appLaunchCounts,
    ) {
        if (openedFolder == null) {
            emptyList()
        } else {
            val memberSet = openedFolder.packageNames.toHashSet()
            AppOrganizer.sortApps(
                apps = uiState.allVisibleApps.filter { it.packageName in memberSet },
                sortOrder = uiState.appsSortOrder,
                customOrder = uiState.customAppOrder,
                launchCounts = uiState.appLaunchCounts,
            )
        }
    }

    LaunchedEffect(openedFolderId, openedFolder, openedFolderApps.isEmpty()) {
        if (openedFolderId != null && (openedFolder == null || openedFolderApps.isEmpty())) {
            openedFolderId = null
        }
    }

    val scheme = LocalPureGVisualScheme.current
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 27.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Lote 1 — Stitch Nothing: cabeçalho técnico "APLICAÇÕES // N INSTALADAS" (só tema Nothing).
        if (scheme.profile.isNothing) {
            NothingAppsHeaderRow(appCount = uiState.allVisibleApps.size)
        }

        // 1. Barra Única do Organizador: filtros inteligentes à esquerda + 3 controlos compactos à direita
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LazyRow(
                state = filterRowState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(
                    items = filterTabs,
                    key = { _, tab ->
                        when (val f = tab.filter) {
                            AppsFilterOption.All -> "all"
                            is AppsFilterOption.ByCategory -> "cat_${f.category.name}"
                            is AppsFilterOption.BySource -> "src_${f.source.name}"
                        }
                    },
                    contentType = { _, _ -> "apps_filter_chip" },
                ) { index, tab ->
                    val label = stringResource(
                        R.string.apps_tab_with_count,
                        stringResource(tab.labelRes),
                        tab.count,
                    )
                    val isSelected = !showHiddenApps && activeFilter == tab.filter
                    val selectFilter = {
                        if (moveMode != null) {
                            onFinishMoveMode()
                        }
                        showHiddenApps = false
                        activeFilter = tab.filter
                    }
                    val targetFocusRequester = when {
                        isSelected || index == firstVisibleFilterIndex -> firstFilterFocusRequester ?: selectedFilterFocusRequester
                        showHiddenApps && index == firstVisibleFilterIndex -> firstFilterFocusRequester
                        else -> null
                    }
                    val baseModifier = (if (targetFocusRequester != null) {
                        Modifier.focusRequester(targetFocusRequester)
                    } else {
                        Modifier
                    }).focusProperties {
                        if (topBarFocusRequester != null) {
                            up = topBarFocusRequester
                        }
                    }

                    var chipFocused by remember { mutableStateOf(false) }
                    val chipShape = when {
                        scheme.profile.isNothing -> RoundedCornerShape(scheme.pillRadius)
                        scheme.profile.isMaterial -> RoundedCornerShape(scheme.chipRadius)
                        else -> CircleShape
                    }
                    Surface(
                        selected = isSelected,
                        onClick = selectFilter,
                        shape = SelectableSurfaceDefaults.shape(shape = chipShape),
                        colors = SelectableSurfaceDefaults.colors(
                            containerColor = scheme.topBarFloatingBackground,
                            contentColor = scheme.itemNormalText,
                            selectedContainerColor = scheme.itemSelectedBg,
                            selectedContentColor = scheme.itemSelectedText,
                            focusedContainerColor = scheme.itemFocusedBg,
                            focusedContentColor = scheme.itemFocusedText,
                            focusedSelectedContainerColor = scheme.itemFocusedBg,
                            focusedSelectedContentColor = scheme.itemFocusedText,
                        ),
                        border = SelectableSurfaceDefaults.border(
                            border = Border.None,
                            selectedBorder = if (scheme.profile.isMaterial) {
                                Border.None
                            } else {
                                Border(
                                    border = BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder),
                                    shape = chipShape,
                                )
                            },
                            focusedBorder = Border(
                                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                                shape = chipShape,
                            ),
                            focusedSelectedBorder = Border(
                                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                                shape = chipShape,
                            ),
                        ),
                        scale = SelectableSurfaceDefaults.scale(
                            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
                            selectedScale = 1.0f,
                            focusedSelectedScale = if (ultraLight) 1.0f else scheme.focusScale,
                        ),
                        modifier = baseModifier
                            .pointerInput(tab.filter) {
                                detectTapGestures { selectFilter() }
                            }
                            .onFocusChanged { chipFocused = it.isFocused },
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = scheme.labelFont,
                                    fontWeight = if (chipFocused || isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                ),
                                color = when {
                                    chipFocused -> scheme.itemFocusedText
                                    isSelected -> scheme.itemSelectedText
                                    else -> scheme.itemNormalText
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // À direita: 3 controlos compactos que exigem sempre premir OK
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OrganizerCompactControlButton(
                    label = if (scheme.profile.isMaterial) {
                        stringResource(
                            R.string.apps_sort_label,
                            stringResource(uiState.appsSortOrder.labelRes),
                        )
                    } else {
                        stringResource(uiState.appsSortOrder.labelRes)
                    },
                    iconRes = R.drawable.ic_sort,
                    onClick = {
                        if (moveMode != null) {
                            onFinishMoveMode()
                        }
                        onCycleSortOrder()
                    },
                    modifier = Modifier.focusProperties {
                        if (topBarFocusRequester != null) {
                            up = topBarFocusRequester
                        }
                    },
                )

                OrganizerHiddenAppsIconButton(
                    selected = showHiddenApps,
                    onClick = {
                        if (moveMode != null) {
                            onFinishMoveMode()
                        }
                        showHiddenApps = !showHiddenApps
                    },
                    modifier = Modifier
                        .focusRequester(hiddenButtonFocusRequester)
                        .focusProperties {
                            if (topBarFocusRequester != null) {
                                up = topBarFocusRequester
                            }
                        },
                )
            }
        }

        // Indicador compacto do Modo Mover apenas quando ativo
        if (moveMode != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.apps_move_mode_banner, moveMode.label),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = scheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(12.dp))
                PureGFilterChip(
                    label = stringResource(R.string.apps_move_mode_done),
                    selected = true,
                    onClick = onFinishMoveMode,
                )
            }
        }

        // 2. Grelha de Aplicações / Pastas / Aplicações Ocultas
        val iconMetrics = uiState.appIconMetrics
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when {
                showHiddenApps && hiddenApps.isEmpty() -> {
                    AppsLightEmptyState(
                        title = stringResource(R.string.apps_hidden_empty_title),
                        description = stringResource(R.string.apps_hidden_empty_desc),
                        iconRes = R.drawable.ic_visibility_off,
                    )
                }

                showHiddenApps -> {
                    val activeFilterTarget = firstFilterFocusRequester ?: selectedFilterFocusRequester
                    if (scheme.profile.isGlass) {
                        // Lote 1 — Glass (Apple tvOS): faixa de vidro + grelha em painel flutuante.
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            GlassHiddenAppsBanner(hiddenCount = hiddenApps.size)
                            GlassAppsGridContainer(
                                showGrabber = false,
                                modifier = Modifier.weight(1f),
                            ) {
                                LazyVerticalGrid(
                                    state = hiddenGridState,
                                    columns = GridCells.Fixed(iconMetrics.gridColumns),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(iconMetrics.gridSpacing),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    itemsIndexed(
                                        items = hiddenApps,
                                        key = { _, app -> "hidden_${app.packageName}" },
                                        contentType = { _, _ -> "hidden_app_tile" },
                                    ) { index, app ->
                                        val firstRowUpModifier = if (index < iconMetrics.gridColumns) {
                                            Modifier.focusProperties { up = activeFilterTarget }
                                        } else {
                                            Modifier
                                        }
                                        PureGAppIconCard(
                                            app = app,
                                            metrics = iconMetrics,
                                            indexInContainer = index,
                                            gridColumns = iconMetrics.gridColumns,
                                            onClick = { onLaunchApp(app) },
                                            onLongClick = { onOpenAppMenu(app) },
                                            showFavoriteBadge = false,
                                            fillAvailableWidth = true,
                                            labelColorOverride = scheme.onSurface,
                                            focusedLabelColorOverride = scheme.onSurface,
                                            surfaceModifier = tileFocusModifier(app, index, firstRowUpModifier),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(scheme.sheetSurface, RoundedCornerShape(14.dp))
                                .border(1.dp, scheme.sheetBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_visibility_off),
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(R.string.apps_hidden_banner_format, hiddenApps.size),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        LazyVerticalGrid(
                            state = hiddenGridState,
                            columns = GridCells.Fixed(iconMetrics.gridColumns),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(iconMetrics.gridSpacing),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            itemsIndexed(
                                items = hiddenApps,
                                key = { _, app -> "hidden_${app.packageName}" },
                                contentType = { _, _ -> "hidden_app_tile" },
                            ) { index, app ->
                                val firstRowUpModifier = if (index < iconMetrics.gridColumns) {
                                    Modifier.focusProperties { up = activeFilterTarget }
                                } else {
                                    Modifier
                                }
                                PureGAppIconCard(
                                    app = app,
                                    metrics = iconMetrics,
                                    indexInContainer = index,
                                    gridColumns = iconMetrics.gridColumns,
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = { onOpenAppMenu(app) },
                                    showFavoriteBadge = false,
                                    fillAvailableWidth = true,
                                    labelColorOverride = scheme.onSurface,
                                    focusedLabelColorOverride = scheme.onSurface,
                                    surfaceModifier = tileFocusModifier(app, index, firstRowUpModifier),
                                )
                            }
                        }
                    }
                    }
                }

                uiState.isLoadingApps && gridEntries.isEmpty() -> {
                    PureGLoadingRow(
                        title = stringResource(R.string.apps_title),
                        description = stringResource(R.string.apps_loading),
                    )
                }

                gridEntries.isEmpty() -> {
                    val emptyLabel = filterTabs
                        .firstOrNull { it.filter == activeFilter }
                        ?.let { stringResource(it.labelRes) }
                        ?: stringResource(R.string.apps_tab_all)
                    AppsLightEmptyState(
                        title = stringResource(R.string.apps_category_empty_title, emptyLabel),
                        description = stringResource(R.string.apps_category_empty_desc),
                        iconRes = R.drawable.ic_apps_grid,
                    )
                }

                activeFilter == AppsFilterOption.All && moveMode == null -> {
                    val activeFilterTarget = firstFilterFocusRequester ?: selectedFilterFocusRequester
                    val groupedSections = remember(gridEntries, uiState.appsViewMode) {
                        val folders = gridEntries.filterIsInstance<AppsGridEntry.FolderEntry>()
                        val standalone = gridEntries.filterIsInstance<AppsGridEntry.AppEntry>()
                        buildList {
                            if (folders.isNotEmpty()) {
                                add(
                                    AppsGroupedRowSection(
                                        key = "folders",
                                        labelRes = R.string.apps_group_folders,
                                        entries = folders,
                                    ),
                                )
                            }
                            when (uiState.appsViewMode) {
                                AppsViewMode.CATEGORY -> {
                                    for (category in AppFunctionalCategory.entries) {
                                        val matching = standalone.filter {
                                            it.app.functionalCategory == category
                                        }
                                        if (matching.isNotEmpty()) {
                                            add(
                                                AppsGroupedRowSection(
                                                    key = "cat_${category.name}",
                                                    labelRes = category.labelRes,
                                                    entries = matching,
                                                ),
                                            )
                                        }
                                    }
                                }

                                AppsViewMode.SOURCE -> {
                                    for (source in AppCategory.visibleSources) {
                                        val matching = standalone.filter {
                                            it.app.category == source
                                        }
                                        if (matching.isNotEmpty()) {
                                            add(
                                                AppsGroupedRowSection(
                                                    key = "src_${source.name}",
                                                    labelRes = source.labelRes,
                                                    entries = matching,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val renderEntryTile: @Composable (Int, AppsGridEntry, Modifier, Boolean, Boolean) -> Unit = { idx, entry, mod, fillWidth, useSchemeLabels ->
                        when (entry) {
                            is AppsGridEntry.FolderEntry -> {
                                PureGAppFolderCard(
                                    folder = entry.folder,
                                    apps = entry.apps,
                                    metrics = iconMetrics,
                                    onClick = { openedFolderId = entry.folder.id },
                                    fillAvailableWidth = fillWidth,
                                    modifier = mod,
                                )
                            }

                            is AppsGridEntry.AppEntry -> {
                                val app = entry.app
                                PureGAppIconCard(
                                    app = app,
                                    metrics = iconMetrics,
                                    indexInContainer = idx,
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = { onOpenAppMenu(app) },
                                    showFavoriteBadge = true,
                                    fillAvailableWidth = fillWidth,
                                    labelColorOverride = if (useSchemeLabels) scheme.onSurface else null,
                                    focusedLabelColorOverride = if (useSchemeLabels) scheme.onSurface else null,
                                    surfaceModifier = tileFocusModifier(app, idx, mod),
                                )
                            }
                        }
                    }

                    when (scheme.profile) {
                        PureGDesignProfile.MATERIAL_TONAL -> {
                            // Material (LauncherX): filtros no topo + grelha tonal full-width,
                            // sem painel lateral nem caixas aninhadas (Lote 1 Stitch).
                            val activeFilterTarget = firstFilterFocusRequester ?: selectedFilterFocusRequester
                            val gridCols = iconMetrics.gridColumns.coerceAtLeast(3)
                            LazyVerticalGrid(
                                state = normalGridState,
                                columns = GridCells.Fixed(gridCols),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(iconMetrics.gridSpacing),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                itemsIndexed(
                                    items = gridEntries,
                                    key = { _, entry -> "tonal_${entry.stableKey}" },
                                    contentType = { _, entry -> AppsGridFocusPolicy.entryContentType(entry) },
                                ) { index, entry ->
                                    val firstRowUpModifier = if (index < gridCols) {
                                        Modifier.focusProperties { up = activeFilterTarget }
                                    } else {
                                        Modifier
                                    }
                                    renderEntryTile(index, entry, firstRowUpModifier, true, true)
                                }
                            }
                        }

                        PureGDesignProfile.GLASS_CRISTAL -> {
                            // Lote 1 — Glass (Apple tvOS): grelha dentro de um painel de vidro
                            // flutuante com pega superior (Stitch `pureg_glass_aplica_es`).
                            GlassAppsGridContainer {
                                LazyVerticalGrid(
                                    state = normalGridState,
                                    columns = GridCells.Fixed(iconMetrics.gridColumns),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(iconMetrics.gridSpacing),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    itemsIndexed(
                                        items = gridEntries,
                                        key = { _, entry -> "cristal_${entry.stableKey}" },
                                        contentType = { _, entry -> AppsGridFocusPolicy.entryContentType(entry) },
                                    ) { index, entry ->
                                        val firstRowUpModifier = if (index < iconMetrics.gridColumns) {
                                            Modifier.focusProperties { up = activeFilterTarget }
                                        } else {
                                            Modifier
                                        }
                                        renderEntryTile(index, entry, firstRowUpModifier, true, true)
                                    }
                                }
                            }
                        }

                        PureGDesignProfile.NOTHING_DOT -> {
                            // Lote 1 — Stitch Nothing: grelha modular dentro do painel técnico
                            // `12.dp` com grelha dot-matrix `8.dp` (condicional a `!ultraLightActive`).
                            val dotCols = iconMetrics.gridColumns.coerceAtLeast(4)
                            NothingAppsGridPanel {
                                LazyVerticalGrid(
                                    state = normalGridState,
                                    columns = GridCells.Fixed(dotCols),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(iconMetrics.gridSpacing),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    itemsIndexed(
                                        items = gridEntries,
                                        key = { _, entry -> "ndot_${entry.stableKey}" },
                                        contentType = { _, entry -> AppsGridFocusPolicy.entryContentType(entry) },
                                    ) { index, entry ->
                                        val firstRowUpModifier = if (index < dotCols) {
                                            Modifier.focusProperties { up = activeFilterTarget }
                                        } else {
                                            Modifier
                                        }
                                        renderEntryTile(index, entry, firstRowUpModifier, true, true)
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    val activeFilterTarget = firstFilterFocusRequester ?: selectedFilterFocusRequester
                    val panelShape = RoundedCornerShape(scheme.cardRadius)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(scheme.sheetSurface, panelShape)
                            .border(1.dp, scheme.sheetBorder, panelShape)
                            .padding(10.dp),
                    ) {
                    LazyVerticalGrid(
                        state = normalGridState,
                        columns = GridCells.Fixed(iconMetrics.gridColumns),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(iconMetrics.gridSpacing),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        itemsIndexed(
                            items = gridEntries,
                            key = { _, entry -> entry.stableKey },
                            contentType = { _, entry -> AppsGridFocusPolicy.entryContentType(entry) },
                        ) { index, entry ->
                            val firstRowUpModifier = if (index < iconMetrics.gridColumns) {
                                Modifier.focusProperties { up = activeFilterTarget }
                            } else {
                                Modifier
                            }
                            when (entry) {
                                is AppsGridEntry.FolderEntry -> {
                                    PureGAppFolderCard(
                                        folder = entry.folder,
                                        apps = entry.apps,
                                        metrics = iconMetrics,
                                        onClick = { openedFolderId = entry.folder.id },
                                        fillAvailableWidth = true,
                                        modifier = firstRowUpModifier,
                                    )
                                }

                                is AppsGridEntry.AppEntry -> {
                                    val app = entry.app
                                    PureGAppIconCard(
                                        app = app,
                                        metrics = iconMetrics,
                                        indexInContainer = index,
                                        isBeingMoved = moveMode?.packageName == app.packageName,
                                        gridColumns = iconMetrics.gridColumns,
                                        onClick = { onLaunchApp(app) },
                                        onLongClick = { onOpenAppMenu(app) },
                                        onMoveDelta = { delta -> onMoveAppDelta(delta, activeFilter) },
                                        onFinishMove = onFinishMoveMode,
                                        showFavoriteBadge = true,
                                        fillAvailableWidth = true,
                                        labelColorOverride = scheme.onSurface,
                                        focusedLabelColorOverride = scheme.onSurface,
                                        surfaceModifier = tileFocusModifier(app, index, firstRowUpModifier),
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }
        }

        // 3. Dica compacta no canto inferior direito apenas quando há aplicações na grelha
        if (!showHiddenApps || hiddenApps.isNotEmpty()) {
            val hintShape = if (scheme.profile.isNothing) {
                RoundedCornerShape(scheme.chipRadius)
            } else {
                CircleShape
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .background(scheme.sheetSurface.copy(alpha = if (scheme.isDay) 0.90f else 0.78f), hintShape)
                        .border(1.dp, scheme.sheetBorder, hintShape)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_remote),
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.apps_compact_hint),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    }

    if (openedFolder != null && openedFolderApps.isNotEmpty()) {
        AppFolderContentsDialog(
            folder = openedFolder,
            apps = openedFolderApps,
            metrics = uiState.appIconMetrics,
            onDismiss = { openedFolderId = null },
            onLaunchApp = { app ->
                openedFolderId = null
                onLaunchApp(app)
            },
            onOpenAppMenu = onOpenAppMenu,
            onUngroupFolder = { folderId ->
                openedFolderId = null
                onUngroupFolder(folderId)
            },
        )
    }
}

@Composable
private fun OrganizerCompactControlButton(
    label: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val pillShape = when {
        scheme.profile.isNothing -> RoundedCornerShape(scheme.pillRadius)
        scheme.profile.isMaterial -> RoundedCornerShape(scheme.chipRadius)
        else -> CircleShape
    }

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape = pillShape),
        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
            containerColor = scheme.itemNormalBg,
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = androidx.tv.material3.ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, scheme.itemNormalBorder),
                shape = pillShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = pillShape,
            ),
            pressedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = pillShape,
            ),
        ),
        scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
        glow = TvFocusDefaults.cardGlow(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = scheme.labelFont,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OrganizerHiddenAppsIconButton(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    // Nothing: cantos geométricos secos 8.dp (zero pílulas circulares).
    val hiddenShape = when {
        scheme.profile.isNothing -> RoundedCornerShape(scheme.chipRadius)
        scheme.profile.isMaterial -> RoundedCornerShape(scheme.chipRadius)
        else -> CircleShape
    }

    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.size(38.dp),
        shape = SelectableSurfaceDefaults.shape(shape = hiddenShape),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = scheme.itemNormalBg,
            contentColor = scheme.onSurface,
            selectedContainerColor = scheme.itemSelectedBg,
            selectedContentColor = scheme.itemSelectedText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            focusedSelectedContainerColor = scheme.itemFocusedBg,
            focusedSelectedContentColor = scheme.itemFocusedText,
        ),
        border = SelectableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = hiddenShape),
            selectedBorder = if (scheme.profile.isMaterial) {
                Border.None
            } else {
                Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = hiddenShape)
            },
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = hiddenShape),
            focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = hiddenShape),
        ),
        scale = SelectableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
            selectedScale = 1.0f,
            focusedSelectedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_visibility_off),
                contentDescription = stringResource(R.string.apps_tab_hidden),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun AppsLightEmptyState(
    title: String,
    description: String,
    @androidx.annotation.DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(scheme.primaryContainer.copy(alpha = 0.72f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = scheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = scheme.headlineFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                shadow = scheme.wallpaperTextShadow,
            ),
            color = scheme.wallpaperText,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = scheme.bodyFont,
                fontSize = 14.sp,
                shadow = scheme.wallpaperTextShadow,
            ),
            color = scheme.wallpaperText.copy(alpha = 0.84f),
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class AppsGroupedRowSection(
    val key: String,
    val labelRes: Int,
    val entries: List<AppsGridEntry>,
)
