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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 48.dp, end = 48.dp, top = 4.dp, bottom = 27.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        val sheetShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(tokens.glassBg, sheetShape)
                .border(1.dp, tokens.border, sheetShape)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(tokens.text.copy(alpha = 0.25f))
                    .align(Alignment.CenterHorizontally),
            )
            val featuredProg = entries.getOrNull(activeQueueIndex)?.second
            val featuredApp = entries.getOrNull(activeQueueIndex)?.first?.appLabel.orEmpty()
            val featuredEp = if (featuredProg != null &&
                !featuredProg.seasonNumber.isNullOrBlank() &&
                !featuredProg.episodeNumber.isNullOrBlank()
            ) {
                " · ${stringResource(R.string.watch_next_episode_format, featuredProg.seasonNumber, featuredProg.episodeNumber)}"
            } else {
                ""
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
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
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = previewItem?.title ?: featuredProg?.title.orEmpty(),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = scheme.displayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                        ),
                        color = tokens.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(tokens.border),
            )

            LazyColumn(
                state = columnState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalFadingEdges(topHeight = 18.dp, bottomHeight = 20.dp, enabled = !ultraLight),
                contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                itemsIndexed(
                    items = shelves,
                    key = { _, shelf -> "gc_shelf:${shelf.packageName}" },
                    contentType = { _, _ -> "glass_service_shelf" },
                ) { shelfIdx, shelf ->
                    val rowState = rememberLazyListState()
                    val firstVisibleItemIndex by remember(rowState) {
                        derivedStateOf { rowState.firstVisibleItemIndex }
                    }
                    val shelfCountText = if (shelf.items.size == 1) {
                        stringResource(R.string.watch_next_queue_count_one)
                    } else {
                        stringResource(R.string.watch_next_queue_count_other, shelf.items.size)
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (shelfIdx > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 2.dp)
                                    .height(1.dp)
                                    .background(tokens.border),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                WatchNextServiceHeaderIcon(
                                    shelf = shelf,
                                    sizeDp = 26.dp,
                                )
                                Text(
                                    text = shelf.appLabel,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = scheme.headlineFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                    ),
                                    color = tokens.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = shelfCountText,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = scheme.labelFont,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = tokens.textMuted,
                                modifier = Modifier
                                    .background(
                                        color = tokens.text.copy(alpha = 0.08f),
                                        shape = CircleShape,
                                    )
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                                maxLines = 1,
                            )
                        }

                        val canScrollBackward by remember(rowState) {
                            derivedStateOf { rowState.canScrollBackward }
                        }
                        val canScrollForward by remember(rowState) {
                            derivedStateOf { rowState.canScrollForward }
                        }
                        LazyRow(
                            state = rowState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalFadingEdges(
                                    startWidth = if (canScrollBackward) 32.dp else 8.dp,
                                    endWidth = if (canScrollForward) 44.dp else 8.dp,
                                    enabled = !ultraLight,
                                ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            itemsIndexed(
                                items = shelf.items,
                                key = { _, program -> "gc:${shelf.packageName}:${program.id}" },
                                contentType = { _, _ -> "watch_next_card" },
                            ) { itemIdx, program ->
                                val globalIdx = globalIndexByKey[shelf.packageName to program.id] ?: 0
                                GlassWatchNextCard(
                                    item = program,
                                    shelf = shelf,
                                    cardFormat = cardFormat,
                                    overridePosterUrl = enrichedPosterUrls[program.id],
                                    isQueueActive = globalIdx == activeQueueIndex,
                                    tokens = tokens,
                                    ultraLight = ultraLight,
                                    onClick = { onOpenProgram(program) },
                                    modifier = Modifier
                                        .then(
                                            if (shelfIdx == firstVisibleShelfIndex &&
                                                itemIdx == firstVisibleItemIndex &&
                                                firstContentFocusRequester != null
                                            ) {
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
                                            if (shelfIdx == 0) {
                                                up = previewPlayFocusRequester
                                            }
                                        },
                                )
                            }
                        }
                    }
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
