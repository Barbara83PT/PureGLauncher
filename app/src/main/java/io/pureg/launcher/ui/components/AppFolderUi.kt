package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.AppFolder
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.feature.apps.AppIconMetrics
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.apps.AppOrganizer
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.TvFocusDefaults
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.glass.GlassTvOsPanel
import io.pureg.launcher.ui.themes.glass.glassTvOsSurface
import io.pureg.launcher.ui.themes.glass.rememberGlassTvOsTokens
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell

/**
 * Cartão tonal escuro de pasta na grelha de Aplicações,
 * com pré-visualização limpa `2x2` dos ícones e o nome da pasta por baixo.
 */
@Composable
fun PureGAppFolderCard(
    folder: AppFolder,
    apps: List<InstalledApp>,
    metrics: AppIconMetrics,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fillAvailableWidth: Boolean = true,
) {
    val scheme = LocalPureGVisualScheme.current
    val performanceProfile = LocalPerformanceProfile.current
    val isBannerMode = metrics.shape == AppIconShape.BANNER || metrics.shape == AppIconShape.SOFT_RECTANGLE
    val cardShape = metrics.shape.composeShape()
    var isFocused by remember { mutableStateOf(false) }

    val widthModifier = if (fillAvailableWidth) {
        modifier.fillMaxWidth()
    } else {
        modifier.width(metrics.rowCardWidth)
    }

    val previewApps = remember(apps) { apps.take(4) }
    val previewRequests = remember(
        previewApps,
        performanceProfile.preferRgb565,
    ) {
        previewApps.map { app ->
            AppIconRequest(
                packageName = app.packageName,
                activityName = app.activityName,
                preferBanner = false,
                targetWidthPx = 48,
                targetHeightPx = 48,
                preferRgb565 = performanceProfile.preferRgb565,
                padNonAdaptiveIcon = false,
            )
        }
    }

    val innerPadding = when {
        metrics.shape == AppIconShape.CIRCLE && metrics.size == AppIconSize.SMALL -> 12.dp
        metrics.shape == AppIconShape.CIRCLE -> 16.dp
        metrics.size == AppIconSize.SMALL -> 9.dp
        else -> 12.dp
    }
    val cellSpacing = if (metrics.size == AppIconSize.SMALL) 4.dp else 6.dp
    val miniCellShape = RoundedCornerShape(
        if (metrics.shape == AppIconShape.CIRCLE) 6.dp else 8.dp,
    )

    Column(
        modifier = widthModifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = if (isBannerMode) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(metrics.shape.aspectRatio),
        ) {
            val glassTokens = rememberGlassTvOsTokens()
            val ultraLight = LocalPerformanceProfile.current.ultraLightActive
            val isGlass = scheme.profile.isGlass
            Surface(
                onClick = onClick,
                modifier = Modifier
                    .fillMaxSize()
                    .onFocusChanged { isFocused = it.isFocused },
                shape = ClickableSurfaceDefaults.shape(shape = cardShape),
                colors = TvFocusDefaults.cardColors(
                    containerColor = if (isGlass) glassTokens.cardRest else scheme.cardSurface,
                    focusedContainerColor = if (isGlass) glassTokens.focusBg else scheme.itemFocusedBg,
                    pressedContainerColor = scheme.itemSelectedBg,
                ),
                border = when {
                    isGlass -> ClickableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, glassTokens.border), shape = cardShape),
                        focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = cardShape),
                    )
                    scheme.profile.isNothing -> ClickableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, scheme.sheetBorder), shape = cardShape),
                        focusedBorder = Border(BorderStroke(2.dp, scheme.itemFocusedBorder), shape = cardShape),
                    )
                    else -> TvFocusDefaults.expressiveCardBorder(shape = cardShape)
                },
                scale = TvFocusDefaults.cardScale(isBanner = isBannerMode),
                glow = TvFocusDefaults.cardGlow(),
            ) {
                val cornerDp = when (metrics.shape) {
                    AppIconShape.BANNER -> 14.dp
                    AppIconShape.SQUARE -> 16.dp
                    AppIconShape.SQUIRCLE -> 22.dp
                    AppIconShape.SOFT_RECTANGLE -> 22.dp
                    AppIconShape.CIRCLE -> 0.dp
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .expressiveFocusChrome(
                            isFocused = isFocused,
                            cornerRadius = cornerDp,
                            isCircle = metrics.shape == AppIconShape.CIRCLE,
                            accentPrimary = scheme.primary,
                            accentSecondary = scheme.tertiary,
                            drawUnfocusedHairline = false,
                        )
                        .clip(cardShape)
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    val gridModifier = if (isBannerMode) {
                        Modifier
                            .fillMaxHeight()
                            .aspectRatio(1f)
                    } else {
                        Modifier.fillMaxSize()
                    }

                    Column(
                        modifier = gridModifier,
                        verticalArrangement = Arrangement.spacedBy(cellSpacing),
                    ) {
                        for (row in 0 until 2) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(cellSpacing),
                            ) {
                                for (col in 0 until 2) {
                                    val idx = row * 2 + col
                                    val req = previewRequests.getOrNull(idx)
                                    val appLabel = previewApps.getOrNull(idx)?.label
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(miniCellShape)
                                            .background(
                                                when {
                                                    scheme.profile.isGlass -> Color.White.copy(alpha = if (scheme.isDay) 0.55f else 0.14f)
                                                    scheme.isDay -> scheme.onSurface.copy(alpha = 0.08f)
                                                    else -> Color.White.copy(alpha = 0.06f)
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (req != null) {
                                            AsyncImage(
                                                model = req,
                                                contentDescription = appLabel,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val labelStyle = if (metrics.size == AppIconSize.SMALL) {
            MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        } else {
            MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
            )
        }

        Text(
            text = if (scheme.profile.isNothing) folder.name.uppercase() else folder.name,
            style = labelStyle.copy(
                fontFamily = if (scheme.profile.isNothing) scheme.labelFont else labelStyle.fontFamily,
                fontSize = if (scheme.profile.isNothing) 12.sp else labelStyle.fontSize,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                shadow = scheme.wallpaperTextShadow,
            ),
            color = if (isFocused) scheme.focusedWallpaperText else scheme.wallpaperText,
            textAlign = if (isBannerMode) TextAlign.Start else TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
        )
    }
}

/**
 * Modal limpo com as aplicações de uma pasta, permitindo abrir (OK) ou gerir no menu de contexto (Manter OK).
 */
@Composable
fun AppFolderContentsDialog(
    folder: AppFolder,
    apps: List<InstalledApp>,
    metrics: AppIconMetrics,
    onDismiss: () -> Unit,
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenAppMenu: (InstalledApp) -> Unit,
    onUngroupFolder: (String) -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val closeFocusRequester = remember(folder.id) { FocusRequester() }
    val firstAppFocusRequester = remember(folder.id) { FocusRequester() }
    var firstAppPlaced by remember(folder.id) { mutableStateOf(false) }
    val confirmKeyGuard = remember(folder.id) { DpadConfirmKeyGuard() }

    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    LaunchedEffect(apps.isEmpty(), firstAppPlaced) {
        if (apps.isEmpty()) {
            withFrameNanos { }
            runCatching { closeFocusRequester.requestFocus() }
        } else {
            withFrameNanos { }
            if (firstAppPlaced) {
                val focused = runCatching { firstAppFocusRequester.requestFocus() }.isSuccess
                if (!focused) {
                    runCatching { closeFocusRequester.requestFocus() }
                }
            } else {
                runCatching { closeFocusRequester.requestFocus() }
            }
        }
    }

    if (scheme.profile.isNothing) {
        // Nothing (ideia1 · Caixa Técnica Indexada): pasta mate sólida border 1.dp,
        // cabeçalho mono PASTA // 0N APPS, ações/apps numerados e BACK para fechar.
        val countCode = String.format("%02d", apps.size)
        NothingOverlayCardShell(
            title = "${folder.name} // $countCode APPS",
            subtitle = stringResource(R.string.nothing_menu_dpad_actions),
            panelWidth = 480.dp,
            onDismiss = { close() },
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PureGFilterChip(
                        label = stringResource(R.string.apps_folder_ungroup).uppercase(),
                        selected = false,
                        onClick = {
                            onDismiss()
                            onUngroupFolder(folder.id)
                        },
                        modifier = if (apps.isEmpty()) Modifier.focusRequester(closeFocusRequester) else Modifier,
                    )
                }
            },
        ) {
            if (apps.isEmpty()) {
                Text(
                    text = stringResource(R.string.apps_folder_empty).uppercase(),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.labelFont),
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                val ultraLight = LocalPerformanceProfile.current.ultraLightActive
                val gridState = rememberLazyGridState()
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 310.dp)
                        .onPreviewKeyEvent(confirmKeyGuard::onPreviewKeyEvent)
                        .verticalFadingEdges(
                            topHeight = if (gridState.canScrollBackward) 10.dp else 0.dp,
                            bottomHeight = if (gridState.canScrollForward) 14.dp else 0.dp,
                            enabled = !ultraLight,
                        ),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(
                        items = apps,
                        key = { _, app -> "nfolder_${app.packageName}" },
                        contentType = { _, _ -> "folder_app_tile" },
                    ) { index, app ->
                        val itemModifier = if (index == 0) {
                            Modifier
                                .onGloballyPositioned { firstAppPlaced = true }
                                .focusRequester(firstAppFocusRequester)
                        } else {
                            Modifier
                        }
                        PureGAppIconCard(
                            app = app,
                            metrics = metrics,
                            indexInContainer = index,
                            onClick = {
                                close()
                                onLaunchApp(app)
                            },
                            onLongClick = { onOpenAppMenu(app) },
                            showFavoriteBadge = true,
                            fillAvailableWidth = true,
                            labelColorOverride = scheme.onSurface,
                            focusedLabelColorOverride = scheme.onSurface,
                            modifier = itemModifier,
                        )
                    }
                }
            }
        }
        return
    }

    if (scheme.profile.isGlass) {
        // Glass (ideia2 · Cinemático Split 42/58): diálogo centrado de vidro (700.dp, radius 28.dp)
        // com pré-visualização 2×2 da pasta à esquerda e apps à direita.
        val glassTokens = rememberGlassTvOsTokens()
        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
        PureGTvDialog(onDismissRequest = { close() }) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 700.dp)
                    .heightIn(max = 470.dp)
                    .glassTvOsSurface(
                        tokens = glassTokens,
                        cornerRadius = 28.dp,
                        ultraLight = ultraLight,
                        baseColor = glassTokens.glassStrong,
                    )
                    .onPreviewKeyEvent(confirmKeyGuard::onPreviewKeyEvent),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(0.42f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val previewApps = remember(apps) { apps.take(4) }
                        val perf = LocalPerformanceProfile.current
                        val previewReqs = remember(previewApps, perf.preferRgb565) {
                            previewApps.map { a ->
                                AppIconRequest(
                                    packageName = a.packageName,
                                    activityName = a.activityName,
                                    preferBanner = false,
                                    targetWidthPx = 64,
                                    targetHeightPx = 64,
                                    preferRgb565 = perf.preferRgb565,
                                    padNonAdaptiveIcon = false,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .glassTvOsSurface(glassTokens, 22.dp, ultraLight, glassTokens.cardRest)
                                .padding(10.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                for (r in 0 until 2) {
                                    Row(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        for (c in 0 until 2) {
                                            val req = previewReqs.getOrNull(r * 2 + c)
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color.White.copy(alpha = if (scheme.isDay) 0.55f else 0.14f)),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (req != null) {
                                                    AsyncImage(
                                                        model = req,
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.fillMaxSize().padding(2.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.displayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                            ),
                            color = glassTokens.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.apps_tab_with_count, folder.name, apps.size),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont),
                            color = glassTokens.textMuted,
                            maxLines = 1,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PureGFilterChip(
                                label = stringResource(R.string.apps_folder_ungroup),
                                selected = false,
                                onClick = {
                                    onDismiss()
                                    onUngroupFolder(folder.id)
                                },
                            )
                            PureGFilterChip(
                                label = stringResource(R.string.app_menu_close),
                                selected = true,
                                onClick = { close() },
                                modifier = Modifier.focusRequester(closeFocusRequester),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(340.dp)
                            .background(glassTokens.border),
                    )

                    if (apps.isEmpty()) {
                        Box(
                            modifier = Modifier.weight(0.58f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.apps_folder_empty),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                                color = glassTokens.textMuted,
                            )
                        }
                    } else {
                        val gridState = rememberLazyGridState()
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(3),
                            modifier = Modifier
                                .weight(0.58f)
                                .heightIn(min = 120.dp, max = 380.dp)
                                .verticalFadingEdges(
                                    topHeight = if (gridState.canScrollBackward) 12.dp else 0.dp,
                                    bottomHeight = if (gridState.canScrollForward) 16.dp else 0.dp,
                                    enabled = !ultraLight,
                                ),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            itemsIndexed(
                                items = apps,
                                key = { _, app -> app.packageName },
                                contentType = { _, _ -> "folder_app_tile" },
                            ) { index, app ->
                                val itemModifier = if (index == 0) {
                                    Modifier
                                        .onGloballyPositioned { firstAppPlaced = true }
                                        .focusRequester(firstAppFocusRequester)
                                } else {
                                    Modifier
                                }
                                PureGAppIconCard(
                                    app = app,
                                    metrics = metrics,
                                    indexInContainer = index,
                                    onClick = {
                                        close()
                                        onLaunchApp(app)
                                    },
                                    onLongClick = { onOpenAppMenu(app) },
                                    showFavoriteBadge = true,
                                    fillAvailableWidth = true,
                                    labelColorOverride = glassTokens.text,
                                    focusedLabelColorOverride = glassTokens.text,
                                    modifier = itemModifier,
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    PureGTvDialog(onDismissRequest = { close() }) {
        BoxWithConstraints {
            val isCompactHeight = maxHeight < 360.dp
            val gridMaxHeight = (maxHeight - 130.dp).coerceIn(120.dp, 330.dp)
            PureGGlassDialogSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 860.dp)
                    .heightIn(max = if (isCompactHeight) maxHeight else 470.dp)
                    .onPreviewKeyEvent(confirmKeyGuard::onPreviewKeyEvent),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isCompactHeight) 18.dp else 24.dp, vertical = if (isCompactHeight) 14.dp else 22.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 12.dp else 18.dp),
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(scheme.surfaceContainerHigh, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_folder),
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.apps_tab_with_count,
                                folder.name,
                                apps.size,
                            ),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PureGFilterChip(
                            label = stringResource(R.string.apps_folder_ungroup),
                            selected = false,
                            onClick = {
                                onDismiss()
                                onUngroupFolder(folder.id)
                            },
                        )
                        PureGFilterChip(
                            label = stringResource(R.string.app_menu_close),
                            selected = true,
                            onClick = { close() },
                            modifier = Modifier.focusRequester(closeFocusRequester),
                        )
                    }
                }

                if (apps.isEmpty()) {
                    PureGSectionCard(
                        title = folder.name,
                        description = stringResource(R.string.apps_folder_empty),
                        iconRes = R.drawable.ic_folder,
                    )
                } else {
                    val modalColumns = metrics.gridColumns.coerceIn(3, 5)
                    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
                    val gridState = rememberLazyGridState()
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(modalColumns),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 120.dp, max = gridMaxHeight)
                            .verticalFadingEdges(
                                topHeight = if (gridState.canScrollBackward) 12.dp else 0.dp,
                                bottomHeight = if (gridState.canScrollForward) 16.dp else 0.dp,
                                enabled = !ultraLight,
                            ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(metrics.gridSpacing),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        itemsIndexed(
                            items = apps,
                            key = { _, app -> app.packageName },
                            contentType = { _, _ -> "folder_app_tile" },
                        ) { index, app ->
                            val itemModifier = if (index == 0) {
                                Modifier
                                    .onGloballyPositioned { firstAppPlaced = true }
                                    .focusRequester(firstAppFocusRequester)
                            } else {
                                Modifier
                            }
                            PureGAppIconCard(
                                app = app,
                                metrics = metrics,
                                indexInContainer = index,
                                onClick = {
                                    close()
                                    onLaunchApp(app)
                                },
                                onLongClick = { onOpenAppMenu(app) },
                                showFavoriteBadge = true,
                                fillAvailableWidth = true,
                                modifier = itemModifier,
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

/**
 * Modal para colocar uma aplicação numa pasta existente (ex.: Sistema / Ferramentas),
 * criar uma pasta nova ou remover a app da pasta atual.
 */
@Composable
fun MoveAppToFolderDialog(
    app: InstalledApp,
    existingFolders: List<AppFolder>,
    onDismiss: () -> Unit,
    onMoveToFolder: (folderId: String, folderName: String) -> Unit,
    onRemoveFromFolders: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val firstFocusRequester = remember(app.packageName) { FocusRequester() }
    val confirmKeyGuard = remember(app.packageName) { DpadConfirmKeyGuard() }
    var newFolderName by remember(app.packageName) { mutableStateOf("") }

    val systemDefaultName = stringResource(R.string.apps_folder_suggested_system)
    val toolsDefaultName = stringResource(R.string.apps_folder_suggested_tools)

    val currentFolder = remember(existingFolders, app.packageName) {
        existingFolders.firstOrNull { app.packageName in it.packageNames }
    }

    val targetOptions = remember(existingFolders, systemDefaultName, toolsDefaultName) {
        val list = ArrayList<AppFolder>(existingFolders.size + 2)
        list.addAll(existingFolders)
        if (list.none { it.name.equals(systemDefaultName, ignoreCase = true) || it.id == "system" }) {
            list += AppFolder(
                id = "system",
                name = systemDefaultName,
                packageNames = emptyList(),
            )
        }
        if (list.none { it.name.equals(toolsDefaultName, ignoreCase = true) || it.id == "tools" }) {
            list += AppFolder(
                id = "tools",
                name = toolsDefaultName,
                packageNames = emptyList(),
            )
        }
        list
    }

    LaunchedEffect(app.packageName) {
        runCatching { firstFocusRequester.requestFocus() }
    }

    val scrollState = rememberScrollState()
    val moveBody: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .onPreviewKeyEvent(confirmKeyGuard::onPreviewKeyEvent)
                .verticalFadingEdges(
                    topHeight = if (scrollState.canScrollBackward) 12.dp else 0.dp,
                    bottomHeight = if (scrollState.canScrollForward) 16.dp else 0.dp,
                    enabled = !ultraLight,
                )
                .verticalScroll(scrollState)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (currentFolder != null) {
                PureGActionRowCard(
                    title = stringResource(R.string.apps_folder_remove_from_folder),
                    subtitle = stringResource(R.string.apps_folder_remove_from_folder_desc),
                    iconVector = Icons.Rounded.Close,
                    accentColor = scheme.tertiary,
                    onClick = onRemoveFromFolders,
                )
            }

            targetOptions.forEachIndexed { index, folderOption ->
                val isCurrent = currentFolder?.id == folderOption.id
                val countLabel = if (folderOption.packageNames.isNotEmpty()) {
                    stringResource(
                        R.string.apps_tab_with_count,
                        folderOption.name,
                        folderOption.packageNames.size,
                    )
                } else {
                    folderOption.name
                }
                PureGActionRowCard(
                    title = countLabel,
                    subtitle = app.label,
                    iconRes = R.drawable.ic_folder,
                    accentColor = if (isCurrent) scheme.success else scheme.primary,
                    trailingText = if (isCurrent) {
                        stringResource(R.string.apps_folder_selected_badge)
                    } else {
                        null
                    },
                    onClick = {
                        onMoveToFolder(folderOption.id, folderOption.name)
                    },
                    modifier = if (index == 0) {
                        Modifier.focusRequester(firstFocusRequester)
                    } else {
                        Modifier
                    },
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PureGTvTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    placeholder = stringResource(R.string.apps_folder_create_placeholder),
                    onImeDone = {
                        val trimmed = newFolderName.trim()
                        if (trimmed.isNotEmpty()) {
                            onMoveToFolder(
                                AppOrganizer.normalizeFolderId(trimmed),
                                trimmed,
                            )
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                PureGFilterChip(
                    label = stringResource(R.string.apps_folder_create_confirm),
                    selected = newFolderName.trim().isNotEmpty(),
                    onClick = {
                        val trimmed = newFolderName.trim()
                        if (trimmed.isNotEmpty()) {
                            onMoveToFolder(
                                AppOrganizer.normalizeFolderId(trimmed),
                                trimmed,
                            )
                        }
                    },
                )
            }

            if (!scheme.profile.isNothing) {
                PureGActionRowCard(
                    title = stringResource(R.string.app_menu_close),
                    subtitle = app.label,
                    iconVector = Icons.Rounded.Close,
                    accentColor = scheme.onSurfaceVariant,
                    onClick = { close() },
                )
            }
        }
    }

    val moveSubtitle = currentFolder?.let {
        stringResource(R.string.app_menu_current_folder_format, it.name)
    }

    when {
        scheme.profile.isNothing -> NothingOverlayCardShell(
            title = stringResource(R.string.apps_folder_move_title, app.label),
            subtitle = moveSubtitle,
            onDismiss = { close() },
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            content = moveBody,
        )
        scheme.profile.isGlass -> GlassOverlayCardShell(
            title = stringResource(R.string.apps_folder_move_title, app.label),
            subtitle = moveSubtitle,
            onDismiss = { close() },
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            content = moveBody,
        )
        else -> PureGSideSheet(
            title = stringResource(R.string.apps_folder_move_title, app.label),
            subtitle = moveSubtitle,
            onDismiss = { close() },
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            content = moveBody,
        )
    }
}
