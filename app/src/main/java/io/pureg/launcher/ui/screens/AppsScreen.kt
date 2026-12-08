package io.pureg.launcher.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import io.pureg.launcher.feature.apps.AppOrganizer
import io.pureg.launcher.feature.apps.AppsFilterOption
import io.pureg.launcher.feature.apps.AppsGridEntry
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.AppTileSource
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.AppFolderContentsDialog
import io.pureg.launcher.ui.components.PureGAppFolderCard
import io.pureg.launcher.ui.components.PureGAppIconCard
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.PureGLoadingRow
import io.pureg.launcher.ui.components.PureGSectionCard
import io.pureg.launcher.ui.components.autoSelectOnFocus
import io.pureg.launcher.ui.components.rememberFocusSelectionDebouncer
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults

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
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    var activeFilter by remember { mutableStateOf<AppsFilterOption>(AppsFilterOption.All) }
    var showHiddenApps by rememberSaveable { mutableStateOf(false) }
    var openedFolderId by rememberSaveable { mutableStateOf<String?>(null) }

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 27.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Barra Única do Organizador: filtros inteligentes à esquerda + 3 controlos compactos à direita
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LazyRow(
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
                        isSelected -> firstFilterFocusRequester ?: selectedFilterFocusRequester
                        showHiddenApps && index == 0 -> firstFilterFocusRequester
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
                    val isOledDaySelected = isSelected &&
                        !chipFocused &&
                        PureGTokens.activeTheme == io.pureg.launcher.ui.theme.MenuThemeMode.GOOGLE_TV &&
                        io.pureg.launcher.ui.theme.LocalMaterialPalette.current.let {
                            it.variant == io.pureg.launcher.ui.theme.MaterialVariant.OLED && !it.isNight
                        }
                    Surface(
                        selected = isSelected,
                        onClick = selectFilter,
                        shape = SelectableSurfaceDefaults.shape(shape = CircleShape),
                        colors = TvFocusDefaults.chipColors(),
                        border = TvFocusDefaults.chipBorder(shape = CircleShape),
                        scale = TvFocusDefaults.chipScale(),
                        modifier = baseModifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = selectFilter,
                            )
                            .onFocusChanged { chipFocused = it.isFocused },
                    ) {
                        Box(
                            modifier = Modifier
                                .then(
                                    if (chipFocused) {
                                        Modifier.background(PureGTokens.FocusChipBackgroundBrush, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = when {
                                    chipFocused -> PureGTokens.FocusContent
                                    isOledDaySelected -> androidx.compose.ui.graphics.Color.White
                                    isSelected -> PureGTokens.OnSurface
                                    else -> PureGTokens.OnSurfaceSecondary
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
                    label = stringResource(uiState.appsSortOrder.labelRes),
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
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureGColors.Secondary,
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
                    PureGSectionCard(
                        title = stringResource(R.string.apps_hidden_empty_title),
                        description = stringResource(R.string.apps_hidden_empty_desc),
                        iconRes = R.drawable.ic_visibility_off,
                    )
                }

                showHiddenApps -> {
                    val activeFilterTarget = firstFilterFocusRequester ?: selectedFilterFocusRequester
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
                                surfaceModifier = firstRowUpModifier,
                            )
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
                    PureGSectionCard(
                        title = stringResource(R.string.apps_category_empty_title, emptyLabel),
                        description = stringResource(R.string.apps_category_empty_desc),
                        iconRes = R.drawable.ic_apps_grid,
                    )
                }

                else -> {
                    val activeFilterTarget = firstFilterFocusRequester ?: selectedFilterFocusRequester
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
                                        surfaceModifier = firstRowUpModifier,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Dica compacta no canto inferior direito apenas quando há aplicações na grelha
        if (!showHiddenApps || hiddenApps.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_remote),
                    contentDescription = null,
                    tint = PureGTokens.WallpaperTextMuted,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.apps_compact_hint),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        shadow = PureGTokens.TextShadow,
                    ),
                    color = PureGTokens.WallpaperText,
                )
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
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = TvFocusDefaults.cardColors(
            containerColor = PureGTokens.SurfaceElevated,
            contentColor = PureGTokens.OnSurface,
            focusedContainerColor = PureGTokens.FocusSurface,
            focusedContentColor = PureGTokens.FocusContent,
            pressedContainerColor = PureGTokens.FocusSurface,
            pressedContentColor = PureGTokens.FocusContent,
        ),
        border = androidx.tv.material3.ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, PureGTokens.BorderSubtle),
                shape = CircleShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, PureGTokens.BorderFocused),
                shape = CircleShape,
            ),
            pressedBorder = Border(
                border = BorderStroke(2.dp, PureGTokens.BorderFocused),
                shape = CircleShape,
            ),
        ),
        scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(
            focusedScale = 1.0f,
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
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.size(38.dp),
        shape = SelectableSurfaceDefaults.shape(shape = CircleShape),
        colors = TvFocusDefaults.chipColors(),
        border = TvFocusDefaults.chipBorder(shape = CircleShape),
        scale = SelectableSurfaceDefaults.scale(
            focusedScale = 1.0f,
            selectedScale = 1.0f,
            focusedSelectedScale = 1.0f,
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
