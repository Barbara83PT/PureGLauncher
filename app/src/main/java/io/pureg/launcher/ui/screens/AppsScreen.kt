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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults
import io.pureg.launcher.ui.themes.glass.GlassAppsGridContainer
import io.pureg.launcher.ui.themes.glass.GlassHiddenAppsBanner
import io.pureg.launcher.ui.themes.material.resolveMaterialAppLabelStyle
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

    fun shouldRestoreFocusAfterHiddenClose(
        wasShowingHiddenApps: Boolean,
        isShowingHiddenApps: Boolean,
    ): Boolean = wasShowingHiddenApps && !isShowingHiddenApps
}

/**
 * Política pura (testável em JVM) de restauro de foco na grelha de Aplicações:
 * devolve o item exato se ainda existir ou o vizinho adjacente após desinstalação/ocultação,
 * além de distinguir `contentType` de pastas vs. aplicações para reutilização Compose (`PERF-12`).
 */
internal object AppsGridFocusPolicy {
    const val CONTENT_TYPE_FOLDER = "apps_folder_tile"
    const val CONTENT_TYPE_APP = "apps_app_tile"
    const val MAX_RESTORE_FOCUS_ATTEMPTS = 3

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
    onModalOverlayChanged: (Boolean) -> Unit = {},
    onExitToHome: () -> Unit = {},
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    var activeFilter by remember { mutableStateOf<AppsFilterOption>(AppsFilterOption.All) }
    var showHiddenApps by rememberSaveable { mutableStateOf(false) }
    var openedFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    val folderFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    fun folderRequesterFor(folderId: String): FocusRequester =
        folderFocusRequesters.getOrPut(folderId) { FocusRequester() }
    var lastFocusedPackageName by rememberSaveable { mutableStateOf<String?>(null) }
    var lastFocusedIndex by rememberSaveable { mutableIntStateOf(0) }
    var lastFocusedInGlassFavStrip by rememberSaveable { mutableStateOf(false) }
    var pendingRestorePackage by remember { mutableStateOf<String?>(null) }
    var folderDialogCloseNonce by remember { mutableIntStateOf(0) }
    var lastClosedFolderId by remember { mutableStateOf<String?>(null) }
    var wasShowingHiddenApps by remember { mutableStateOf(false) }
    val activeRestoreRequester = restoreItemFocusRequester ?: remember { FocusRequester() }

    var consumedBackDown by remember { mutableStateOf(false) }
    val hiddenBackEnabled = AppsScreenBackPolicy.shouldCloseHiddenAppsOnBack(
        showHiddenApps = showHiddenApps,
        hasOpenedFolder = openedFolderId != null,
    )

    BackHandler(enabled = hiddenBackEnabled) {
        showHiddenApps = false
    }

    val normalGridState = rememberLazyGridState()
    val hiddenGridState = rememberLazyGridState()
    val firstVisibleNormalIndex by remember(normalGridState) {
        derivedStateOf { normalGridState.firstVisibleItemIndex }
    }
    val firstVisibleHiddenIndex by remember(hiddenGridState) {
        derivedStateOf { hiddenGridState.firstVisibleItemIndex }
    }
    val selectedFilterFocusRequester = remember { FocusRequester() }
    val sortButtonFocusRequester = remember { FocusRequester() }
    val hiddenButtonFocusRequester = remember { FocusRequester() }
    val firstGridItemFocusRequester = remember { FocusRequester() }
    val firstFavoriteStripRequester = remember { FocusRequester() }
    var glassFocusedDetailLabel by remember { mutableStateOf<String?>(null) }
    // Linha de filtros de Aplicações: dono do requester de descida da TopBar é o
    // primeiro filtro visível (ou o selecionado); nunca depende do índice 0 desmontado.
    val filterRowState = rememberLazyListState()
    val firstVisibleFilterIndex by remember(filterRowState) {
        derivedStateOf { filterRowState.firstVisibleItemIndex }
    }

    fun requestFolderCloseFocus(folderId: String?) {
        lastClosedFolderId = folderId
        folderDialogCloseNonce += 1
    }

    LaunchedEffect(folderDialogCloseNonce) {
        if (folderDialogCloseNonce > 0) {
            withFrameNanos { }
            val closedFolderId = lastClosedFolderId
            val folderStillExists = closedFolderId != null &&
                uiState.appFolders.any { it.id == closedFolderId }
            val focusedFolderTile = if (folderStillExists) {
                val requester = closedFolderId?.let { folderFocusRequesters[it] }
                requester != null && runCatching { requester.requestFocus() }.isSuccess
            } else {
                false
            }
            if (!focusedFolderTile) {
                runCatching {
                    if (showHiddenApps) {
                        hiddenButtonFocusRequester.requestFocus()
                    } else {
                        firstGridItemFocusRequester.requestFocus()
                    }
                }
            }
        }
    }

    LaunchedEffect(showHiddenApps) {
        if (AppsScreenBackPolicy.shouldRestoreFocusAfterHiddenClose(
                wasShowingHiddenApps = wasShowingHiddenApps,
                isShowingHiddenApps = showHiddenApps,
            )
        ) {
            withFrameNanos { }
            val focusedHiddenButton = runCatching { hiddenButtonFocusRequester.requestFocus() }.isSuccess
            if (!focusedHiddenButton) {
                runCatching { firstGridItemFocusRequester.requestFocus() }
            }
        }
        wasShowingHiddenApps = showHiddenApps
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
    LaunchedEffect(pendingRestorePackage, trackedVisiblePackages, gridEntries, showHiddenApps) {
        val target = pendingRestorePackage ?: return@LaunchedEffect
        val targetIndex = if (showHiddenApps) {
            trackedVisiblePackages.indexOf(target)
        } else {
            gridEntries.indexOfFirst { entry ->
                (entry as? AppsGridEntry.AppEntry)?.app?.packageName == target
            }
        }
        if (targetIndex < 0) return@LaunchedEffect
        val targetGridState = if (showHiddenApps) hiddenGridState else normalGridState
        var focused = false
        var attempt = 0
        while (attempt < AppsGridFocusPolicy.MAX_RESTORE_FOCUS_ATTEMPTS && !focused) {
            if (attempt == 0) {
                runCatching { targetGridState.scrollToItem(targetIndex) }
            }
            withFrameNanos { }
            focused = runCatching { activeRestoreRequester.requestFocus() }.isSuccess
            attempt += 1
        }
        if (focused) {
            pendingRestorePackage = null
        }
    }
    val tileFocusModifier: (InstalledApp, Int, Modifier) -> Modifier = { app, fallbackIdx, base ->
        val restoreTarget = pendingRestorePackage ?: lastFocusedPackageName
        base
            .then(
                if (!lastFocusedInGlassFavStrip && app.packageName == restoreTarget) {
                    Modifier.focusRequester(activeRestoreRequester)
                } else {
                    Modifier
                },
            )
            .onFocusChanged { focusState ->
                if (focusState.isFocused) {
                    lastFocusedInGlassFavStrip = false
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

    val hasFolderDialogOpen = openedFolder != null
    LaunchedEffect(hasFolderDialogOpen) {
        onModalOverlayChanged(hasFolderDialogOpen)
    }
    DisposableEffect(Unit) {
        onDispose { onModalOverlayChanged(false) }
    }

    LaunchedEffect(openedFolderId, openedFolder, openedFolderApps.isEmpty()) {
        if (openedFolderId != null && (openedFolder == null || openedFolderApps.isEmpty())) {
            openedFolderId = null
            requestFolderCloseFocus(null)
        }
    }

    val scheme = LocalPureGVisualScheme.current
    val moveModeActive = moveMode != null
    Box(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (hasFolderDialogOpen || moveModeActive) return@onPreviewKeyEvent false
                val isBackKey = keyEvent.key == Key.Back || keyEvent.key == Key.Escape ||
                    keyEvent.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_BACK
                if (!isBackKey) return@onPreviewKeyEvent false
                when (keyEvent.type) {
                    KeyEventType.KeyDown -> {
                        if (keyEvent.nativeKeyEvent.repeatCount == 0) {
                            consumedBackDown = true
                            if (hiddenBackEnabled) {
                                showHiddenApps = false
                            } else {
                                onExitToHome()
                            }
                        }
                        true
                    }
                    KeyEventType.KeyUp -> {
                        val wasConsumed = consumedBackDown
                        consumedBackDown = false
                        wasConsumed
                    }
                    else -> false
                }
            },
    ) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 27.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Barra do Organizador compacta: no Material (ideia1 · Tonal Fluido), bandeja de filtros
        // em pílula (com contadores e auto-seleção no foco) à esquerda + Ordenar/Ocultas à direita.
        // No Nothing (ideia1), cabeçalho "APLICAÇÕES // N INSTALADAS" à esquerda na mesma linha!
        val organizerLayoutDirection = LocalLayoutDirection.current
        val isMaterialApps = scheme.profile.isMaterial
        val isGlassApps = scheme.profile.isGlass
        val showFilterTray = (isMaterialApps || isGlassApps) && !showHiddenApps && filterTabs.size > 1
        val showMaterialFilterTray = showFilterTray
        val materialFilterDebouncer = rememberFocusSelectionDebouncer(debounceMillis = 120L)
        val hasGridContent = (!showHiddenApps && gridEntries.isNotEmpty()) ||
            (showHiddenApps && hiddenApps.isNotEmpty())
        val isGlassFavStripVisible = isGlassApps && !showHiddenApps && activeFilter == AppsFilterOption.All && uiState.favoriteApps.isNotEmpty()
        val downFromOrganizer = if (isGlassFavStripVisible) {
            firstFavoriteStripRequester
        } else if (hasGridContent) {
            firstGridItemFocusRequester
        } else {
            null
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showMaterialFilterTray) {
                LazyRow(
                    state = filterRowState,
                    modifier = Modifier
                        .weight(1f)
                        .background(
                            if (isGlassApps) scheme.topBarFloatingBackground else scheme.surfaceContainerLow,
                            CircleShape,
                        )
                        .then(
                            if (isGlassApps) Modifier.border(1.dp, scheme.hudBorder, CircleShape) else Modifier,
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    itemsIndexed(
                        items = filterTabs,
                        key = { _, t -> "mtab_${t.filter}" },
                    ) { tIdx, tab ->
                        val isSelected = tab.filter == activeFilter
                        val chipLabel = "${stringResource(tab.labelRes)} ${tab.count}"
                        PureGFilterChip(
                            label = chipLabel,
                            selected = isSelected,
                            onClick = { activeFilter = tab.filter },
                            modifier = Modifier
                                .then(
                                    if (isSelected && firstFilterFocusRequester != null) {
                                        Modifier.focusRequester(firstFilterFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                )
                                .then(
                                    if (isSelected) {
                                        Modifier.focusRequester(selectedFilterFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                )
                                .autoSelectOnFocus(
                                    debouncer = materialFilterDebouncer,
                                    key = tab.filter.toString(),
                                    isSelected = isSelected,
                                    onSelect = { activeFilter = tab.filter },
                                )
                                .focusProperties {
                                    if (topBarFocusRequester != null) {
                                        up = topBarFocusRequester
                                    }
                                    if (downFromOrganizer != null) {
                                        down = downFromOrganizer
                                    }
                                    if (tIdx == 0) {
                                        applyHorizontalFocus(
                                            layoutDirection = organizerLayoutDirection,
                                            start = FocusRequester.Cancel,
                                        )
                                    }
                                    if (tIdx == filterTabs.lastIndex) {
                                        applyHorizontalFocus(
                                            layoutDirection = organizerLayoutDirection,
                                            end = sortButtonFocusRequester,
                                        )
                                    }
                                },
                        )
                    }
                }
            } else if (scheme.profile.isNothing) {
                NothingAppsHeaderRow(appCount = uiState.allVisibleApps.size)
                Spacer(modifier = Modifier.weight(1f))
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            if (!showHiddenApps) {
                OrganizerCompactControlButton(
                    label = stringResource(uiState.appsSortOrder.labelRes),
                    iconRes = R.drawable.ic_tune,
                    onClick = {
                        if (moveMode != null) {
                            onFinishMoveMode()
                        }
                        onCycleSortOrder()
                    },
                    modifier = Modifier
                        .then(
                            if (!showMaterialFilterTray && gridEntries.isEmpty() && firstFilterFocusRequester != null) {
                                Modifier.focusRequester(firstFilterFocusRequester)
                            } else {
                                Modifier
                            },
                        )
                        .focusRequester(sortButtonFocusRequester)
                        .focusProperties {
                            if (topBarFocusRequester != null) {
                                up = topBarFocusRequester
                            }
                            if (downFromOrganizer != null) {
                                down = downFromOrganizer
                            }
                            applyHorizontalFocus(
                                layoutDirection = organizerLayoutDirection,
                                start = if (showMaterialFilterTray) {
                                    selectedFilterFocusRequester
                                } else if (scheme.profile.isNothing && firstFilterFocusRequester != null) {
                                    firstFilterFocusRequester
                                } else {
                                    FocusRequester.Cancel
                                },
                                end = hiddenButtonFocusRequester,
                            )
                        },
                )
            }
            OrganizerHiddenAppsIconButton(
                selected = showHiddenApps,
                onClick = {
                    if (moveMode != null) {
                        onFinishMoveMode()
                    }
                    activeFilter = AppsFilterOption.All
                    showHiddenApps = !showHiddenApps
                },
                modifier = Modifier
                    .focusRequester(hiddenButtonFocusRequester)
                    .then(
                        if (showHiddenApps && firstFilterFocusRequester != null) {
                            Modifier.focusRequester(firstFilterFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                    .focusProperties {
                        if (topBarFocusRequester != null) {
                            up = topBarFocusRequester
                        }
                        if (downFromOrganizer != null) {
                            down = downFromOrganizer
                        }
                        applyHorizontalFocus(
                            layoutDirection = organizerLayoutDirection,
                            start = if (!showHiddenApps) sortButtonFocusRequester else FocusRequester.Cancel,
                            end = FocusRequester.Cancel,
                        )
                    },
            )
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
                    val hiddenCount = hiddenApps.size
                    val hiddenCols = iconMetrics.gridColumns
                    val hiddenLastRowStart = ((hiddenCount - 1).coerceAtLeast(0) / hiddenCols) * hiddenCols
                    val hiddenTileModifier: (Int) -> Modifier = { index ->
                        val isFirstRow = index < hiddenCols
                        val isLastRow = index >= hiddenLastRowStart
                        val isFirstCol = index % hiddenCols == 0
                        val isLastCol = (index + 1) % hiddenCols == 0 || index == hiddenApps.lastIndex
                        val boundaryMod = Modifier.focusProperties {
                            if (isFirstRow) {
                                up = hiddenButtonFocusRequester
                            }
                            if (isLastRow) {
                                down = FocusRequester.Cancel
                            }
                            applyHorizontalFocus(
                                layoutDirection = organizerLayoutDirection,
                                start = if (isFirstCol) FocusRequester.Cancel else null,
                                end = if (isLastCol) FocusRequester.Cancel else null,
                            )
                        }
                        if (index == firstVisibleHiddenIndex) {
                            boundaryMod.focusRequester(firstGridItemFocusRequester)
                        } else {
                            boundaryMod
                        }
                    }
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
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalFadingEdges(
                                            topHeight = 14.dp,
                                            bottomHeight = 26.dp,
                                            enabled = !ultraLight,
                                        ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(iconMetrics.gridSpacing),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    itemsIndexed(
                                        items = hiddenApps,
                                        key = { _, app -> "hidden_${app.packageName}" },
                                        contentType = { _, _ -> "hidden_app_tile" },
                                    ) { index, app ->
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
                                            surfaceModifier = tileFocusModifier(app, index, hiddenTileModifier(index)),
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
                                .weight(1f)
                                .verticalFadingEdges(
                                    topHeight = 14.dp,
                                    bottomHeight = 26.dp,
                                    enabled = !ultraLight,
                                ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(iconMetrics.gridSpacing),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            itemsIndexed(
                                items = hiddenApps,
                                key = { _, app -> "hidden_${app.packageName}" },
                                contentType = { _, _ -> "hidden_app_tile" },
                            ) { index, app ->
                                val hasDynamicScene = uiState.dynamicWallpaperUiState.isEnabled &&
                                    uiState.dynamicWallpaperUiState.scene != null
                                val materialHiddenLabelStyle = if (scheme.profile.isMaterial) {
                                    resolveMaterialAppLabelStyle(
                                        isDay = scheme.isDay,
                                        hasDynamicScene = hasDynamicScene,
                                        schemeOnSurface = scheme.onSurface,
                                        dynamicWallpaper = uiState.dynamicWallpaperUiState,
                                    )
                                } else {
                                    null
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
                                    labelColorOverride = if (materialHiddenLabelStyle != null) {
                                        materialHiddenLabelStyle.labelColorOverride
                                    } else {
                                        scheme.onSurface
                                    },
                                    focusedLabelColorOverride = if (materialHiddenLabelStyle != null) {
                                        materialHiddenLabelStyle.labelColorOverride
                                    } else {
                                        scheme.onSurface
                                    },
                                    labelBackdropColor = materialHiddenLabelStyle?.labelBackdropColor,
                                    labelBackdropBorderColor = materialHiddenLabelStyle?.labelBackdropBorderColor,
                                    surfaceModifier = tileFocusModifier(app, index, hiddenTileModifier(index)),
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

                activeFilter == AppsFilterOption.All || scheme.profile.isNothing -> {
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

                    val renderEntryTile: @Composable (Int, AppsGridEntry, Modifier, Boolean, Boolean, Int) -> Unit = { idx, entry, mod, fillWidth, useSchemeLabels, cols ->
                        val hasDynamicSceneForLabels = uiState.dynamicWallpaperUiState.isEnabled &&
                            uiState.dynamicWallpaperUiState.scene != null
                        val materialLabelStyle = if (scheme.profile.isMaterial) {
                            resolveMaterialAppLabelStyle(
                                isDay = scheme.isDay,
                                hasDynamicScene = hasDynamicSceneForLabels,
                                schemeOnSurface = scheme.onSurface,
                                dynamicWallpaper = uiState.dynamicWallpaperUiState,
                            )
                        } else {
                            null
                        }
                        val firstItemModifier = if (idx == firstVisibleNormalIndex) {
                            mod.focusRequester(firstGridItemFocusRequester)
                        } else {
                            mod
                        }
                        when (entry) {
                            is AppsGridEntry.FolderEntry -> {
                                PureGAppFolderCard(
                                    folder = entry.folder,
                                    apps = entry.apps,
                                    metrics = iconMetrics,
                                    onClick = { openedFolderId = entry.folder.id },
                                    fillAvailableWidth = fillWidth,
                                    modifier = firstItemModifier.focusRequester(folderRequesterFor(entry.folder.id)),
                                )
                            }

                            is AppsGridEntry.AppEntry -> {
                                val app = entry.app
                                PureGAppIconCard(
                                    app = app,
                                    metrics = iconMetrics,
                                    indexInContainer = idx,
                                    isBeingMoved = moveMode?.packageName == app.packageName,
                                    gridColumns = cols,
                                    onClick = { onLaunchApp(app) },
                                    onLongClick = { onOpenAppMenu(app) },
                                    onMoveDelta = { delta -> onMoveAppDelta(delta, activeFilter) },
                                    onFinishMove = onFinishMoveMode,
                                    showFavoriteBadge = true,
                                    fillAvailableWidth = fillWidth,
                                    labelColorOverride = if (materialLabelStyle != null) {
                                        materialLabelStyle.labelColorOverride
                                    } else if (useSchemeLabels) {
                                        scheme.onSurface
                                    } else {
                                        null
                                    },
                                    focusedLabelColorOverride = if (materialLabelStyle != null) {
                                        materialLabelStyle.labelColorOverride
                                    } else if (useSchemeLabels) {
                                        scheme.onSurface
                                    } else {
                                        null
                                    },
                                    labelBackdropColor = materialLabelStyle?.labelBackdropColor,
                                    labelBackdropBorderColor = materialLabelStyle?.labelBackdropBorderColor,
                                    surfaceModifier = tileFocusModifier(app, idx, firstItemModifier),
                                )
                            }
                        }
                    }

                    when (scheme.profile) {
                        PureGDesignProfile.MATERIAL_TONAL -> {
                            // Material (ideia1 · Tonal Fluido): bandeja de filtros acima (sempre visível)
                            // + grelha respirável de 5 colunas (gap 18.dp).
                            val hasDynamicScene = uiState.dynamicWallpaperUiState.isEnabled &&
                                uiState.dynamicWallpaperUiState.scene != null
                            val gridCols = 5.coerceAtMost(iconMetrics.gridColumns.coerceAtLeast(3))
                            LazyVerticalGrid(
                                state = normalGridState,
                                columns = GridCells.Fixed(gridCols),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalFadingEdges(
                                        topHeight = 14.dp,
                                        bottomHeight = 26.dp,
                                        enabled = !ultraLight,
                                    ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                itemsIndexed(
                                    items = gridEntries,
                                    key = { _, entry -> "tonal_${entry.stableKey}" },
                                    contentType = { _, entry -> AppsGridFocusPolicy.entryContentType(entry) },
                                ) { index, entry ->
                                    val lastRowStart = ((gridEntries.size - 1).coerceAtLeast(0) / gridCols) * gridCols
                                    val isFirstCol = index % gridCols == 0
                                    val isLastCol = (index + 1) % gridCols == 0 || index == gridEntries.lastIndex
                                    val boundaryModifier = Modifier.focusProperties {
                                        if (index < gridCols) {
                                            up = if (showMaterialFilterTray) {
                                                selectedFilterFocusRequester
                                            } else {
                                                sortButtonFocusRequester
                                            }
                                        }
                                        if (index >= lastRowStart) {
                                            down = FocusRequester.Cancel
                                        }
                                        applyHorizontalFocus(
                                            layoutDirection = organizerLayoutDirection,
                                            start = if (isFirstCol) FocusRequester.Cancel else null,
                                            end = if (isLastCol) FocusRequester.Cancel else null,
                                        )
                                    }
                                    renderEntryTile(index, entry, boundaryModifier, true, !hasDynamicScene, gridCols)
                                }
                            }
                        }

                        PureGDesignProfile.GLASS_CRISTAL -> {
                            // Glass (ideia2 · Cinema Espacial — Vitrine 2 Zonas):
                            // faixa superior de vidro para Favoritas (~124.dp) + detalhe flutuante à direita +
                            // painel principal inferior de vidro com grelha de 5 colunas (gap 16.dp).
                            val glassCols = 5
                            val focusedDetailText = glassFocusedDetailLabel ?: uiState.favoriteApps.firstOrNull()?.label
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (uiState.favoriteApps.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.home_favorites_title).uppercase(),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = scheme.labelFont,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.9.sp,
                                            ),
                                            color = scheme.primary,
                                            maxLines = 1,
                                        )
                                        if (!focusedDetailText.isNullOrBlank()) {
                                            Text(
                                                text = focusedDetailText,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = scheme.displayFont,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    GlassAppsGridContainer(
                                        showGrabber = false,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(132.dp),
                                    ) {
                                        LazyRow(
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            itemsIndexed(
                                                items = uiState.favoriteApps,
                                                key = { _, fav -> "gfav_${fav.packageName}" },
                                            ) { fIdx, fav ->
                                                PureGAppIconCard(
                                                    app = fav,
                                                    metrics = iconMetrics,
                                                    indexInContainer = fIdx,
                                                    onClick = { onLaunchApp(fav) },
                                                    onLongClick = { onOpenAppMenu(fav) },
                                                    showFavoriteBadge = false,
                                                    showLabel = true,
                                                    fillAvailableWidth = false,
                                                    labelColorOverride = scheme.onSurface,
                                                    focusedLabelColorOverride = scheme.onSurface,
                                                    modifier = Modifier.width(120.dp),
                                                    surfaceModifier = Modifier
                                                        .then(
                                                            if (fIdx == 0) {
                                                                Modifier.focusRequester(firstFavoriteStripRequester)
                                                            } else {
                                                                Modifier
                                                            },
                                                        )
                                                        .then(
                                                            if (lastFocusedInGlassFavStrip && fav.packageName == (pendingRestorePackage ?: lastFocusedPackageName)) {
                                                                Modifier.focusRequester(activeRestoreRequester)
                                                            } else {
                                                                Modifier
                                                            },
                                                        )
                                                        .onFocusChanged {
                                                            if (it.isFocused) {
                                                                lastFocusedInGlassFavStrip = true
                                                                lastFocusedPackageName = fav.packageName
                                                                glassFocusedDetailLabel = fav.label
                                                            }
                                                        }
                                                        .focusProperties {
                                                            up = if (showMaterialFilterTray) {
                                                                selectedFilterFocusRequester
                                                            } else {
                                                                sortButtonFocusRequester
                                                            }
                                                            down = firstGridItemFocusRequester
                                                            if (fIdx == 0) {
                                                                applyHorizontalFocus(
                                                                    layoutDirection = organizerLayoutDirection,
                                                                    start = FocusRequester.Cancel,
                                                                )
                                                            }
                                                            if (fIdx == uiState.favoriteApps.lastIndex) {
                                                                applyHorizontalFocus(
                                                                    layoutDirection = organizerLayoutDirection,
                                                                    end = FocusRequester.Cancel,
                                                                )
                                                            }
                                                        },
                                                )
                                            }
                                        }
                                    }
                                }

                                GlassAppsGridContainer(
                                    showGrabber = false,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    LazyVerticalGrid(
                                        state = normalGridState,
                                        columns = GridCells.Fixed(glassCols),
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalFadingEdges(
                                                topHeight = 14.dp,
                                                bottomHeight = 26.dp,
                                                enabled = !ultraLight,
                                            ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        itemsIndexed(
                                            items = gridEntries,
                                            key = { _, entry -> "cristal_${entry.stableKey}" },
                                            contentType = { _, entry -> AppsGridFocusPolicy.entryContentType(entry) },
                                        ) { index, entry ->
                                            val entryLabel = when (entry) {
                                                is AppsGridEntry.FolderEntry -> entry.folder.name
                                                is AppsGridEntry.AppEntry -> entry.app.label
                                            }
                                            val glassLastRowStart = ((gridEntries.size - 1).coerceAtLeast(0) / glassCols) * glassCols
                                            val isGlassFirstCol = index % glassCols == 0
                                            val isGlassLastCol = (index + 1) % glassCols == 0 || index == gridEntries.lastIndex
                                            val firstRowUpModifier = Modifier.focusProperties {
                                                if (index < glassCols) {
                                                    up = if (uiState.favoriteApps.isNotEmpty()) {
                                                        firstFavoriteStripRequester
                                                    } else if (showMaterialFilterTray) {
                                                        selectedFilterFocusRequester
                                                    } else {
                                                        sortButtonFocusRequester
                                                    }
                                                }
                                                if (index >= glassLastRowStart) {
                                                    down = FocusRequester.Cancel
                                                }
                                                applyHorizontalFocus(
                                                    layoutDirection = organizerLayoutDirection,
                                                    start = if (isGlassFirstCol) FocusRequester.Cancel else null,
                                                    end = if (isGlassLastCol) FocusRequester.Cancel else null,
                                                )
                                            }.onFocusChanged {
                                                if (it.hasFocus) {
                                                    glassFocusedDetailLabel = entryLabel
                                                }
                                            }
                                            renderEntryTile(index, entry, firstRowUpModifier, true, true, glassCols)
                                        }
                                    }
                                }
                            }
                        }

                        PureGDesignProfile.NOTHING_DOT -> {
                            // Bloco Técnico (ideia1): painel único 2 zonas com rail de filtros numerados 01–N
                            // à esquerda (184.dp) + divisória 1.dp + grelha direita. Zero dot-matrix.
                            val dotCols = (iconMetrics.gridColumns - 1).coerceAtLeast(4)
                            val railRequesters = remember(filterTabs.size) { List(filterTabs.size) { FocusRequester() } }
                            val activeRailIdx = filterTabs.indexOfFirst { it.filter == activeFilter }.coerceAtLeast(0)
                            val activeRailRequester = railRequesters.getOrNull(activeRailIdx) ?: FocusRequester.Cancel
                            val appsLayoutDir = LocalLayoutDirection.current
                            NothingAppsGridPanel {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .width(184.dp)
                                            .fillMaxHeight()
                                            .padding(vertical = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        filterTabs.forEachIndexed { fIdx, tab ->
                                            val selectedTab = tab.filter == activeFilter
                                            var tabFocused by remember { mutableStateOf(false) }
                                            val chipShape = RoundedCornerShape(scheme.chipRadius)
                                            Surface(
                                                selected = selectedTab,
                                                onClick = { activeFilter = tab.filter },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .then(
                                                        if (selectedTab && firstFilterFocusRequester != null) {
                                                            Modifier.focusRequester(firstFilterFocusRequester)
                                                        } else {
                                                            Modifier
                                                        },
                                                    )
                                                    .focusRequester(railRequesters[fIdx])
                                                    .onFocusChanged { tabFocused = it.isFocused }
                                                    .focusProperties {
                                                        if (fIdx == 0) {
                                                            up = topBarFocusRequester ?: FocusRequester.Cancel
                                                        }
                                                        if (fIdx == filterTabs.lastIndex) {
                                                            down = FocusRequester.Cancel
                                                        }
                                                        applyHorizontalFocus(
                                                            layoutDirection = appsLayoutDir,
                                                            start = FocusRequester.Cancel,
                                                            end = if (gridEntries.isNotEmpty()) firstGridItemFocusRequester else FocusRequester.Cancel,
                                                        )
                                                    },
                                                shape = SelectableSurfaceDefaults.shape(shape = chipShape),
                                                colors = SelectableSurfaceDefaults.colors(
                                                    containerColor = scheme.surfaceContainer,
                                                    contentColor = scheme.onSurfaceVariant,
                                                    selectedContainerColor = scheme.surfaceContainerHigh,
                                                    selectedContentColor = scheme.onSurface,
                                                    focusedContainerColor = scheme.itemFocusedBg,
                                                    focusedContentColor = scheme.itemFocusedText,
                                                    focusedSelectedContainerColor = scheme.itemFocusedBg,
                                                    focusedSelectedContentColor = scheme.itemFocusedText,
                                                ),
                                                border = SelectableSurfaceDefaults.border(
                                                    border = Border(BorderStroke(1.dp, scheme.sheetBorder), shape = chipShape),
                                                    selectedBorder = Border(BorderStroke(1.dp, scheme.primary), shape = chipShape),
                                                    focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = chipShape),
                                                    focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = chipShape),
                                                ),
                                                scale = TvFocusDefaults.chipScale(),
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text(
                                                        text = String.format("%02d", fIdx + 1),
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontFamily = scheme.labelFont,
                                                            fontSize = 11.sp,
                                                            fontFeatureSettings = "tnum",
                                                        ),
                                                        color = if (tabFocused) scheme.itemFocusedText else scheme.onSurfaceVariant,
                                                    )
                                                    Text(
                                                        text = stringResource(tab.labelRes).uppercase(),
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontFamily = scheme.headlineFont,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                        ),
                                                        color = if (tabFocused) scheme.itemFocusedText else if (selectedTab) scheme.onSurface else scheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Text(
                                                        text = tab.count.toString(),
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = scheme.labelFont,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            fontFeatureSettings = "tnum",
                                                        ),
                                                        color = if (tabFocused) scheme.itemFocusedText.copy(alpha = 0.8f) else scheme.onSurfaceVariant,
                                                    )
                                                    if (selectedTab && !tabFocused) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(6.dp)
                                                                .background(scheme.primary, CircleShape),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .width(1.dp)
                                            .background(scheme.dividerSubtle),
                                    )

                                    LazyVerticalGrid(
                                        state = normalGridState,
                                        columns = GridCells.Fixed(dotCols),
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .verticalFadingEdges(
                                                topHeight = 14.dp,
                                                bottomHeight = 26.dp,
                                                enabled = !ultraLight,
                                            ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(iconMetrics.gridSpacing),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        itemsIndexed(
                                            items = gridEntries,
                                            key = { _, entry -> "ndot_${entry.stableKey}" },
                                            contentType = { _, entry -> AppsGridFocusPolicy.entryContentType(entry) },
                                        ) { index, entry ->
                                            val dotLastRowStart = ((gridEntries.size - 1).coerceAtLeast(0) / dotCols) * dotCols
                                            val isDotLastCol = (index + 1) % dotCols == 0 || index == gridEntries.lastIndex
                                            val rowFocusMod = Modifier
                                                .then(
                                                    if (index == firstVisibleNormalIndex) {
                                                        Modifier.focusRequester(firstGridItemFocusRequester)
                                                    } else {
                                                        Modifier
                                                    },
                                                )
                                                .focusProperties {
                                                    if (index < dotCols) {
                                                        up = activeRailRequester
                                                    }
                                                    if (index >= dotLastRowStart) {
                                                        down = FocusRequester.Cancel
                                                    }
                                                    applyHorizontalFocus(
                                                        layoutDirection = appsLayoutDir,
                                                        start = if (index % dotCols == 0) activeRailRequester else null,
                                                        end = if (isDotLastCol) FocusRequester.Cancel else null,
                                                    )
                                                }
                                            renderEntryTile(index, entry, rowFocusMod, true, true, dotCols)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    val isMaterialFiltered = scheme.profile.isMaterial
                    val effectiveCols = if (isMaterialFiltered) {
                        5.coerceAtMost(iconMetrics.gridColumns.coerceAtLeast(3))
                    } else {
                        iconMetrics.gridColumns
                    }
                    val effectiveSpacing = if (isMaterialFiltered) 18.dp else iconMetrics.gridSpacing
                    val panelShape = RoundedCornerShape(scheme.cardRadius)
                    Box(
                        modifier = if (isMaterialFiltered) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .fillMaxSize()
                                .background(scheme.sheetSurface, panelShape)
                                .border(1.dp, scheme.sheetBorder, panelShape)
                                .padding(10.dp)
                        },
                    ) {
                    LazyVerticalGrid(
                        state = normalGridState,
                        columns = GridCells.Fixed(effectiveCols),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalFadingEdges(
                                topHeight = 14.dp,
                                bottomHeight = 26.dp,
                                enabled = !ultraLight,
                            ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(effectiveSpacing),
                        verticalArrangement = Arrangement.spacedBy(if (isMaterialFiltered) 18.dp else 16.dp),
                    ) {
                        itemsIndexed(
                            items = gridEntries,
                            key = { _, entry -> entry.stableKey },
                            contentType = { _, entry -> AppsGridFocusPolicy.entryContentType(entry) },
                        ) { index, entry ->
                            val filtLastRowStart = ((gridEntries.size - 1).coerceAtLeast(0) / effectiveCols) * effectiveCols
                            val isFiltFirstCol = index % effectiveCols == 0
                            val isFiltLastCol = (index + 1) % effectiveCols == 0 || index == gridEntries.lastIndex
                            val baseRowMod = Modifier.focusProperties {
                                if (index < effectiveCols) {
                                    up = if (showMaterialFilterTray) {
                                        selectedFilterFocusRequester
                                    } else {
                                        sortButtonFocusRequester
                                    }
                                }
                                if (index >= filtLastRowStart) {
                                    down = FocusRequester.Cancel
                                }
                                applyHorizontalFocus(
                                    layoutDirection = organizerLayoutDirection,
                                    start = if (isFiltFirstCol) FocusRequester.Cancel else null,
                                    end = if (isFiltLastCol) FocusRequester.Cancel else null,
                                )
                            }
                            val firstRowUpModifier = if (index == firstVisibleNormalIndex) {
                                baseRowMod.focusRequester(firstGridItemFocusRequester)
                            } else {
                                baseRowMod
                            }
                            when (entry) {
                                is AppsGridEntry.FolderEntry -> {
                                    PureGAppFolderCard(
                                        folder = entry.folder,
                                        apps = entry.apps,
                                        metrics = iconMetrics,
                                        onClick = { openedFolderId = entry.folder.id },
                                        fillAvailableWidth = true,
                                        modifier = firstRowUpModifier.focusRequester(folderRequesterFor(entry.folder.id)),
                                    )
                                }

                                is AppsGridEntry.AppEntry -> {
                                    val app = entry.app
                                    PureGAppIconCard(
                                        app = app,
                                        metrics = iconMetrics,
                                        indexInContainer = index,
                                        isBeingMoved = moveMode?.packageName == app.packageName,
                                        gridColumns = effectiveCols,
                                        onClick = { onLaunchApp(app) },
                                        onLongClick = { onOpenAppMenu(app) },
                                        onMoveDelta = { delta -> onMoveAppDelta(delta, activeFilter) },
                                        onFinishMove = onFinishMoveMode,
                                        showFavoriteBadge = true,
                                        fillAvailableWidth = true,
                                        labelColorOverride = if (isMaterialFiltered) {
                                            val hasDyn = uiState.dynamicWallpaperUiState.isEnabled &&
                                                uiState.dynamicWallpaperUiState.scene != null
                                            resolveMaterialAppLabelStyle(
                                                isDay = scheme.isDay,
                                                hasDynamicScene = hasDyn,
                                                schemeOnSurface = scheme.onSurface,
                                                dynamicWallpaper = uiState.dynamicWallpaperUiState,
                                            ).labelColorOverride
                                        } else {
                                            scheme.onSurface
                                        },
                                        focusedLabelColorOverride = if (isMaterialFiltered) {
                                            val hasDyn = uiState.dynamicWallpaperUiState.isEnabled &&
                                                uiState.dynamicWallpaperUiState.scene != null
                                            resolveMaterialAppLabelStyle(
                                                isDay = scheme.isDay,
                                                hasDynamicScene = hasDyn,
                                                schemeOnSurface = scheme.onSurface,
                                                dynamicWallpaper = uiState.dynamicWallpaperUiState,
                                            ).labelColorOverride
                                        } else {
                                            scheme.onSurface
                                        },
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
            onDismiss = {
                openedFolderId = null
                requestFolderCloseFocus(openedFolder.id)
            },
            onLaunchApp = { app ->
                openedFolderId = null
                requestFolderCloseFocus(openedFolder.id)
                onLaunchApp(app)
            },
            onOpenAppMenu = onOpenAppMenu,
            onUngroupFolder = { folderId ->
                openedFolderId = null
                requestFolderCloseFocus(null)
                onUngroupFolder(folderId)
            },
            onClosedFocusRequester = folderFocusRequesters[openedFolder.id],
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
    // Material: botão circular tonal idêntico aos 4 botões utilitários da TopBar (40.dp / 20.dp).
    // Nothing: cantos geométricos secos 8.dp (zero pílulas circulares).
    val isMaterial = scheme.profile.isMaterial
    val isNothing = scheme.profile.isNothing
    val hiddenShape = if (isNothing) {
        RoundedCornerShape(scheme.chipRadius)
    } else {
        CircleShape
    }
    val buttonSize = if (isMaterial || isNothing) 40.dp else 38.dp
    val iconSize = if (isMaterial || isNothing) 20.dp else 18.dp
    val containerColor = when {
        isMaterial -> scheme.surfaceContainerLow.copy(alpha = 0.82f)
        isNothing && scheme.isDay -> Color.White.copy(alpha = 0.66f)
        isNothing -> scheme.surfaceContainer.copy(alpha = 0.90f)
        else -> scheme.itemNormalBg
    }
    val normalBorder = when {
        isMaterial -> Border.None
        isNothing -> Border(BorderStroke(1.dp, scheme.sheetBorder), shape = hiddenShape)
        else -> Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = hiddenShape)
    }

    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.size(buttonSize),
        shape = SelectableSurfaceDefaults.shape(shape = hiddenShape),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = containerColor,
            contentColor = scheme.onSurface,
            selectedContainerColor = if (isMaterial) scheme.settingsSelectedBg else scheme.itemSelectedBg,
            selectedContentColor = if (isMaterial) scheme.settingsSelectedIcon else scheme.itemSelectedText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            focusedSelectedContainerColor = scheme.itemFocusedBg,
            focusedSelectedContentColor = scheme.itemFocusedText,
        ),
        border = SelectableSurfaceDefaults.border(
            border = normalBorder,
            selectedBorder = if (isMaterial) {
                Border(BorderStroke(1.5.dp, scheme.settingsSelectedBorder), shape = hiddenShape)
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
                modifier = Modifier.size(iconSize),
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
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val emptyShape = RoundedCornerShape(scheme.cardRadius)
        Column(
            modifier = Modifier
                .background(scheme.sheetSurface, emptyShape)
                .border(1.dp, scheme.sheetBorder, emptyShape)
                .padding(horizontal = 36.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        scheme.primaryContainer.copy(alpha = 0.72f),
                        if (scheme.profile.isNothing) RoundedCornerShape(scheme.chipRadius) else CircleShape,
                    ),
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
                ),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 14.sp,
                ),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private data class AppsGroupedRowSection(
    val key: String,
    val labelRes: Int,
    val entries: List<AppsGridEntry>,
)
