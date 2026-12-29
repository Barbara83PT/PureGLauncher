package io.pureg.launcher.ui.themes.glass

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import io.pureg.launcher.ui.components.horizontalFadingEdges
import io.pureg.launcher.ui.components.verticalFadingEdges
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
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
import io.pureg.launcher.ui.screens.WatchNextArtworkImage
import io.pureg.launcher.ui.screens.WatchNextPosterAppFallback
import io.pureg.launcher.ui.screens.WatchNextServiceHeaderIcon
import io.pureg.launcher.ui.screens.buildItemMetadataSubtitle
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Ecrã `Continuar a Ver` exclusivo do tema **PureG Glass** (tvOS):
 * folha de vidro translúcida com destaque do item focado + botão `Retomar` no topo
 * e prateleiras horizontais (`LazyColumn` de `LazyRow`) claramente separadas por serviço,
 * com divisores subtis, contadores de itens e *White Focus Pill* sem cortes de glow.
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
    onResumePreview: () -> Unit,
    firstContentFocusRequester: FocusRequester?,
    upFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current
    val previewPlayFocusRequester = remember { FocusRequester() }
    val columnState = rememberLazyListState()
    val firstVisibleShelfIndex by remember(columnState) {
        derivedStateOf { columnState.firstVisibleItemIndex }
    }
    val globalIndexByKey = remember(entries) {
        entries.mapIndexed { idx, (s, p) -> (s.packageName to p.id) to idx }.toMap()
    }

    // Cinema Espacial (ideia2 · Hero Full-Bleed + Dock):
    // 62% superiores dedicados ao Cinema Hero com título grande, metadados em cápsulas e botão Retomar;
    // dock horizontal única flutuante de vidro nos ~38% inferiores (radius 28.dp).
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 27.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // 1. Cinema Hero flutuante (topo/centro desimpedido sobre o backdrop)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 4.dp, vertical = 12.dp),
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
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = previewItem?.title ?: featuredProg?.title.orEmpty(),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = scheme.displayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 42.sp,
                    lineHeight = 46.sp,
                    letterSpacing = (-0.6).sp,
                ),
                color = tokens.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (featuredMeta.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = featuredMeta,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 15.sp,
                    ),
                    color = tokens.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            GlassWatchNextResumeButton(
                ultraLight = ultraLight,
                onClick = onResumePreview,
                modifier = Modifier
                    .focusRequester(previewPlayFocusRequester)
                    .focusProperties {
                        if (upFocusRequester != null) {
                            up = upFocusRequester
                        }
                        if (firstContentFocusRequester != null) {
                            down = firstContentFocusRequester
                        }
                    },
            )
        }

        // 2. Dock horizontal única flutuante de vidro (radius 28.dp) nos ~38% inferiores
        val dockShape = RoundedCornerShape(28.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassTvOsSurface(tokens = tokens, cornerRadius = 28.dp, ultraLight = ultraLight, baseColor = tokens.glassBg)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (shelves.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    shelves.forEachIndexed { sIdx, shelf ->
                        val isActive = sIdx == safeShelfIndex
                        var tabFocused by remember { mutableStateOf(false) }
                        Surface(
                            onClick = { activeShelfIndex = sIdx },
                            modifier = Modifier.onFocusChanged {
                                tabFocused = it.isFocused
                                if (it.isFocused) activeShelfIndex = sIdx
                            },
                            shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = if (isActive) scheme.itemSelectedBg else Color.Transparent,
                                contentColor = if (isActive) scheme.itemSelectedText else tokens.textMuted,
                                focusedContainerColor = tokens.focusBg,
                                focusedContentColor = tokens.focusText,
                            ),
                            border = ClickableSurfaceDefaults.border(
                                border = Border.None,
                                focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = CircleShape),
                            ),
                            scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_TAB),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                                    color = if (tabFocused) tokens.focusText else if (isActive) scheme.itemSelectedText else tokens.textMuted,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            val rowState = rememberLazyListState()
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
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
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
                                if (itemIdx == 0 && firstContentFocusRequester != null) {
                                    Modifier.focusRequester(firstContentFocusRequester)
                                } else {
                                    Modifier
                                },
                            )
                            .onFocusChanged {
                                if (it.isFocused) {
                                    onActiveQueueIndexChange(globalIdx)
                                    onProgramFocused(program)
                                }
                            }
                            .focusProperties {
                                up = previewPlayFocusRequester
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassWatchNextResumeButton(
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val tokens = rememberGlassTvOsTokens()
    val buttonShape = RoundedCornerShape(999.dp)

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = buttonShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.primary,
            contentColor = scheme.onPrimary,
            focusedContainerColor = tokens.focusBg,
            focusedContentColor = tokens.focusText,
            pressedContainerColor = tokens.focusBg,
            pressedContentColor = tokens.focusText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, tokens.border), shape = buttonShape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = buttonShape),
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = if (ultraLight || !LocalPerformanceProfile.current.enableHeavyShadowsAndGlow) {
                Glow.None
            } else {
                Glow(elevationColor = scheme.scrim.copy(alpha = 0.45f), elevation = 18.dp)
            },
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_CARD,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.watch_next_resume_button),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = LocalPureGVisualScheme.current.labelFont,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

/**
 * Cartão tvOS da prateleira horizontal (capa limpa + título + subtítulo + barra de progresso),
 * sem repetição do badge da app (já apresentado no cabeçalho do stream).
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
    val posterWidthPx = when {
        isPosterMode && ultraLight -> 200
        isPosterMode -> 280
        ultraLight -> 320
        else -> 440
    }
    val posterHeightPx = when {
        isPosterMode && ultraLight -> 300
        isPosterMode -> 420
        ultraLight -> 180
        else -> 248
    }
    val cardShape = RoundedCornerShape(GlassTvOsDimensions.cardRadius)
    var isFocused by remember { mutableStateOf(false) }
    val resolvedArtworkUri = overridePosterUrl?.takeIf { it.isNotBlank() } ?: item.posterUri
    var posterLoadFailed by remember(resolvedArtworkUri) { mutableStateOf(false) }
    val metadataSubtitle = buildItemMetadataSubtitle(item).orEmpty()

    Surface(
        onClick = onClick,
        modifier = modifier
            .width(if (isPosterMode) 138.dp else 186.dp)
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isPosterMode) 2f / 3f else 16f / 9f)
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

                val progress = item.progressFraction
                if (progress != null && progress > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(scheme.scrim.copy(alpha = 0.45f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                                .height(4.dp)
                                .background(
                                    if (isFocused) tokens.focusText else scheme.accent,
                                    RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp),
                                ),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontSize = 14.sp,
                        lineHeight = 17.sp,
                        fontWeight = if (isFocused || isQueueActive) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = if (isFocused) tokens.focusText else tokens.text,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = metadataSubtitle.ifBlank { " " },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 12.sp,
                    ),
                    color = if (isFocused) tokens.focusSubtext else tokens.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
