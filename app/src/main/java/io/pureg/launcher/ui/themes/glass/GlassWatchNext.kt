package io.pureg.launcher.ui.themes.glass

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.request.ImageRequest
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.watchnext.ContinueWatchingItem
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.watchnext.WatchNextServiceShelf
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.horizontalFadingEdges
import io.pureg.launcher.ui.screens.WatchNextArtworkImage
import io.pureg.launcher.ui.screens.WatchNextPosterAppFallback
import io.pureg.launcher.ui.screens.WatchNextServiceHeaderIcon
import io.pureg.launcher.ui.screens.buildItemMetadataSubtitle
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Ecrã `Continuar a Ver` exclusivo do tema **PureG Glass** (tvOS):
 * 1. Seletor de serviços de streaming no topo (focado primeiro por `TopBar ↓`);
 * 2. Cinema Hero flutuante sem botão `Retomar` (mais espaço para sinopse e metadados);
 * 3. Dock horizontal flutuante de vidro com cartões panorâmicos 16:9 limpos e barra fora da capa.
 */
@Composable
fun GlassWatchNextSheet(
    shelves: List<WatchNextServiceShelf>,
    entries: List<Pair<WatchNextServiceShelf, WatchNextProgramItem>>,
    cardFormat: WatchNextCardFormat,
    enrichedPosterUrls: Map<String, String>,
    activeQueueIndex: Int,
    previewItem: ContinueWatchingItem?,
    onActiveQueueIndexChange: (Int) -> Unit,
    onProgramFocused: (WatchNextProgramItem) -> Unit,
    onOpenProgram: (WatchNextProgramItem) -> Unit,
    firstContentFocusRequester: FocusRequester?,
    upFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current
    val globalIndexByKey = remember(entries) {
        entries.mapIndexed { idx, (s, p) -> (s.packageName to p.id) to idx }.toMap()
    }

    val hasMultipleShelves = shelves.size > 1
    var activeShelfIndex by remember(shelves.size) { mutableStateOf(0) }
    val safeShelfIndex = activeShelfIndex.coerceIn(0, (shelves.lastIndex).coerceAtLeast(0))
    val activeShelf = shelves.getOrNull(safeShelfIndex) ?: return
    val featuredEntry = entries.getOrNull(activeQueueIndex)
    val featuredProg = featuredEntry?.second ?: activeShelf.items.firstOrNull()
    val featuredApp = featuredEntry?.first?.appLabel ?: activeShelf.appLabel
    val featuredEp = if (featuredProg != null &&
        !featuredProg.seasonNumber.isNullOrBlank() &&
        !featuredProg.episodeNumber.isNullOrBlank()
    ) {
        stringResource(R.string.watch_next_episode_format, featuredProg.seasonNumber, featuredProg.episodeNumber)
    } else {
        ""
    }
    val featuredMeta = featuredProg?.let { buildItemMetadataSubtitle(it) }.orEmpty()
    val featuredOverview = previewItem?.overview?.trim().orEmpty()
    val activeShelfRowState = rememberLazyListState()
    val activeTabFocusRequester = remember { FocusRequester() }
    val firstCardFocusRequester = remember { FocusRequester() }
    val lastFocusedIndexByShelf = remember { androidx.compose.runtime.mutableStateMapOf<String, Int>() }
    val rememberedIndexForShelf = (lastFocusedIndexByShelf[activeShelf.packageName] ?: 0)
        .coerceIn(0, activeShelf.items.lastIndex.coerceAtLeast(0))
    val layoutDirection = LocalLayoutDirection.current

    LaunchedEffect(safeShelfIndex) {
        activeShelfRowState.scrollToItem(0)
        val firstItem = activeShelf.items.firstOrNull() ?: return@LaunchedEffect
        val firstGlobalIdx = globalIndexByKey[activeShelf.packageName to firstItem.id] ?: return@LaunchedEffect
        if (entries.getOrNull(activeQueueIndex)?.first?.packageName != activeShelf.packageName) {
            onActiveQueueIndexChange(firstGlobalIdx)
            onProgramFocused(firstItem)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 4.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // 1. Seletor de serviços de streaming no topo (logo abaixo da TopBar)
        if (hasMultipleShelves) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(
                    items = shelves,
                    key = { _, s -> "gc_tab:${s.packageName}" },
                ) { sIdx, shelf ->
                    val isActive = sIdx == safeShelfIndex
                    var tabFocused by remember { mutableStateOf(false) }
                    Surface(
                        onClick = { activeShelfIndex = sIdx },
                        modifier = Modifier
                            .then(
                                if (isActive) {
                                    Modifier
                                        .focusRequester(activeTabFocusRequester)
                                        .then(
                                            if (firstContentFocusRequester != null) {
                                                Modifier.focusRequester(firstContentFocusRequester)
                                            } else {
                                                Modifier
                                            },
                                        )
                                } else {
                                    Modifier
                                },
                            )
                            .onFocusChanged {
                                tabFocused = it.isFocused
                                if (it.isFocused) activeShelfIndex = sIdx
                            }
                            .focusProperties {
                                if (upFocusRequester != null) up = upFocusRequester
                                down = firstCardFocusRequester
                                if (sIdx == 0) {
                                    applyHorizontalFocus(
                                        layoutDirection = layoutDirection,
                                        start = FocusRequester.Cancel,
                                    )
                                }
                                if (sIdx == shelves.lastIndex) {
                                    applyHorizontalFocus(
                                        layoutDirection = layoutDirection,
                                        end = FocusRequester.Cancel,
                                    )
                                }
                            },
                        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = if (isActive) tokens.pillBg else Color.Transparent,
                            contentColor = if (isActive) tokens.text else tokens.textMuted,
                            focusedContainerColor = tokens.focusBg,
                            focusedContentColor = tokens.focusText,
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = if (isActive) Border(BorderStroke(1.dp, tokens.border), shape = CircleShape) else Border.None,
                            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = CircleShape),
                        ),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_TAB),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            WatchNextServiceHeaderIcon(shelf = shelf, sizeDp = 18.dp)
                            Text(
                                text = shelf.appLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = if (isActive || tabFocused) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = if (tabFocused) tokens.focusText else if (isActive) tokens.text else tokens.textMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // 2. Cinema Hero flutuante (sem botão Retomar — mais espaço para título, metadados e sinopse)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = featuredApp,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = scheme.labelFont,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = tokens.text,
                    modifier = Modifier
                        .glassTvOsSurface(tokens = tokens, cornerRadius = 999.dp, ultraLight = ultraLight, baseColor = tokens.pillBg)
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    maxLines = 1,
                )
                if (featuredEp.isNotBlank()) {
                    Text(
                        text = featuredEp,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                        color = tokens.text,
                        modifier = Modifier
                            .glassTvOsSurface(tokens = tokens, cornerRadius = 999.dp, ultraLight = ultraLight, baseColor = tokens.pillBg)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        maxLines = 1,
                    )
                }
                previewItem?.releaseYear?.takeIf { it > 0 }?.let { yr ->
                    Text(
                        text = yr.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontFeatureSettings = "tnum",
                        ),
                        color = tokens.text,
                        modifier = Modifier
                            .glassTvOsSurface(tokens = tokens, cornerRadius = 999.dp, ultraLight = ultraLight, baseColor = tokens.pillBg)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        maxLines = 1,
                    )
                }
                if (featuredMeta.isNotBlank()) {
                    Text(
                        text = featuredMeta,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.bodyFont),
                        color = tokens.textMuted,
                        modifier = Modifier
                            .glassTvOsSurface(tokens = tokens, cornerRadius = 999.dp, ultraLight = ultraLight, baseColor = tokens.pillBg)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = previewItem?.title ?: featuredProg?.title.orEmpty(),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = scheme.displayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 44.sp,
                    lineHeight = 48.sp,
                    letterSpacing = (-0.6).sp,
                    shadow = androidx.compose.ui.graphics.Shadow(
                        color = if (scheme.isDay) Color(0xC0FFFFFF) else Color(0xB8000000),
                        offset = androidx.compose.ui.geometry.Offset(0f, 1f),
                        blurRadius = 10f,
                    ),
                ),
                color = tokens.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (featuredOverview.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = featuredOverview,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                    ),
                    color = tokens.textMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // 3. Dock horizontal única flutuante de vidro (radius 28.dp) com capas panorâmicas 16:9 limpas
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassTvOsSurface(tokens = tokens, cornerRadius = 28.dp, ultraLight = ultraLight, baseColor = tokens.glassBg)
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            val rowState = activeShelfRowState
            val canScrollBackward by remember(rowState) { derivedStateOf { rowState.canScrollBackward } }
            val canScrollForward by remember(rowState) { derivedStateOf { rowState.canScrollForward } }
            LazyRow(
                state = rowState,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalFadingEdges(
                        startWidth = if (canScrollBackward) 32.dp else 8.dp,
                        endWidth = if (canScrollForward) 44.dp else 8.dp,
                        enabled = !ultraLight,
                    ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(
                    items = activeShelf.items,
                    key = { _, program -> "gc_dock:${activeShelf.packageName}:${program.id}" },
                    contentType = { _, _ -> "watch_next_card" },
                ) { itemIdx, program ->
                    val globalIdx = globalIndexByKey[activeShelf.packageName to program.id] ?: 0
                    GlassWatchNextCard(
                        item = program,
                        shelf = activeShelf,
                        cardFormat = cardFormat,
                        overridePosterUrl = enrichedPosterUrls[program.id],
                        isQueueActive = globalIdx == activeQueueIndex,
                        tokens = tokens,
                        ultraLight = ultraLight,
                        onClick = { onOpenProgram(program) },
                        modifier = Modifier
                            .then(
                                if (itemIdx == rememberedIndexForShelf) {
                                    Modifier.focusRequester(firstCardFocusRequester)
                                } else {
                                    Modifier
                                },
                            )
                            .then(
                                if (!hasMultipleShelves && itemIdx == 0 && firstContentFocusRequester != null) {
                                    Modifier.focusRequester(firstContentFocusRequester)
                                } else {
                                    Modifier
                                },
                            )
                            .onFocusChanged {
                                if (it.isFocused) {
                                    lastFocusedIndexByShelf[activeShelf.packageName] = itemIdx
                                    onActiveQueueIndexChange(globalIdx)
                                    onProgramFocused(program)
                                }
                            }
                            .focusProperties {
                                up = if (hasMultipleShelves) {
                                    activeTabFocusRequester
                                } else {
                                    upFocusRequester ?: FocusRequester.Cancel
                                }
                                down = FocusRequester.Cancel
                                if (itemIdx == 0) {
                                    applyHorizontalFocus(
                                        layoutDirection = layoutDirection,
                                        start = FocusRequester.Cancel,
                                    )
                                }
                                if (itemIdx == activeShelf.items.lastIndex) {
                                    applyHorizontalFocus(
                                        layoutDirection = layoutDirection,
                                        end = FocusRequester.Cancel,
                                    )
                                }
                            },
                    )
                }
            }
        }
    }
}

/**
 * Cartão tvOS da prateleira horizontal: capa panorâmica 16:9 limpa, barra de progresso fora da imagem,
 * título e subtítulo abaixo.
 */
@Composable
private fun GlassWatchNextCard(
    item: WatchNextProgramItem,
    shelf: WatchNextServiceShelf,
    cardFormat: WatchNextCardFormat,
    overridePosterUrl: String?,
    isQueueActive: Boolean,
    tokens: GlassTvOsTokens,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val context = LocalContext.current
    val profile = LocalPerformanceProfile.current
    val isPosterMode = cardFormat == WatchNextCardFormat.POSTER
    val slotRatio = if (isPosterMode) 2f / 3f else 16f / 9f
    val posterWidthPx = when {
        isPosterMode && ultraLight -> 200
        isPosterMode -> 280
        ultraLight -> 320
        else -> 512
    }
    val posterHeightPx = when {
        isPosterMode && ultraLight -> 300
        isPosterMode -> 420
        ultraLight -> 180
        else -> 288
    }
    val cardShape = RoundedCornerShape(GlassTvOsDimensions.cardRadius)
    var isFocused by remember { mutableStateOf(false) }
    val resolvedArtworkUri = overridePosterUrl?.takeIf { it.isNotBlank() } ?: item.posterUri
    var posterLoadFailed by remember(resolvedArtworkUri) { mutableStateOf(false) }
    val metadataSubtitle = buildItemMetadataSubtitle(item).orEmpty()

    Surface(
        onClick = onClick,
        modifier = modifier
            .width(if (isPosterMode) 138.dp else 206.dp)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = tokens.cardRest,
            contentColor = tokens.text,
            focusedContainerColor = tokens.focusBg,
            focusedContentColor = tokens.focusText,
            pressedContainerColor = tokens.focusBg,
            pressedContentColor = tokens.focusText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = if (isQueueActive) scheme.selectedBorderWidth else 1.dp,
                    color = if (isQueueActive) scheme.itemSelectedBorder else tokens.border,
                ),
                shape = cardShape,
            ),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = cardShape),
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = if (ultraLight || !profile.enableHeavyShadowsAndGlow) {
                Glow.None
            } else {
                Glow(elevationColor = scheme.scrim.copy(alpha = 0.50f), elevation = 20.dp)
            },
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_CARD,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Capa 100% limpa (barra de progresso fora da imagem)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(slotRatio)
                    .background(tokens.cardHover),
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
                    WatchNextArtworkImage(
                        imageRequest = request,
                        contentDescription = item.title,
                        isLandscapeSlot = !isPosterMode,
                        slotAspectRatio = slotRatio,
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

            // Barra de progresso fora da imagem
            val progress = item.progressFraction
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(scheme.scrim.copy(alpha = 0.25f)),
            ) {
                if (progress != null && progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                            .height(4.dp)
                            .background(if (isFocused) tokens.focusText else scheme.accent),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = if (isFocused || isQueueActive) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = if (isFocused) tokens.focusText else tokens.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = metadataSubtitle.ifBlank { " " },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 11.sp,
                    ),
                    color = if (isFocused) tokens.focusSubtext else tokens.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
