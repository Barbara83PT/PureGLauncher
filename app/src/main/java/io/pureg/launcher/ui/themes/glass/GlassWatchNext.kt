package io.pureg.launcher.ui.themes.glass

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.watchnext.ContinueWatchingItem
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.watchnext.WatchNextServiceShelf
import io.pureg.launcher.ui.screens.WatchNextPosterAppFallback
import io.pureg.launcher.ui.screens.buildItemMetadataSubtitle
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Lote 1 — Ecrã `Continuar a Ver` exclusivo do tema `PureG Glass`: artework no
 * topo + folha de vidro tvOS suspensa na base com o item em destaque, botão
 * `Retomar` e grelha 2 colunas de cartões panorâmicos com *White Focus Pill*.
 * Toda a lógica da fila, cartFormat, enriquecimento TMDB e restauração de foco
 * de `WatchNextScreen` é preservada.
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
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    firstVisibleWatchNextIndex: Int,
    firstContentFocusRequester: FocusRequester?,
    upFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current
    val previewPlayFocusRequester = remember { FocusRequester() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 48.dp, end = 48.dp, top = 8.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        Spacer(modifier = Modifier.weight(0.24f))
        val sheetShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.76f)
                .background(tokens.glassBg, sheetShape)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            up = upFocusRequester ?: FocusRequester.Default
                        },
                )
            }
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                shelves.forEachIndexed { shelfIdx, shelf ->
                    item(
                        key = "gc_hdr:${shelf.packageName}",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = "watch_next_service_header",
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = if (shelfIdx == 0) 0.dp else 8.dp, bottom = 2.dp),
                        ) {
                            val serviceIconReq = remember(shelf.packageName, shelf.activityName) {
                                io.pureg.launcher.feature.apps.AppIconRequest(
                                    packageName = shelf.packageName,
                                    activityName = shelf.activityName,
                                    preferBanner = false,
                                    padNonAdaptiveIcon = true,
                                    targetWidthPx = 56,
                                    targetHeightPx = 56,
                                    preferRgb565 = false,
                                )
                            }
                            AsyncImage(
                                model = serviceIconReq,
                                contentDescription = shelf.appLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape),
                            )
                            Text(
                                text = shelf.appLabel,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                ),
                                color = tokens.text,
                            )
                        }
                    }
                    gridItemsIndexed(
                        items = shelf.items,
                        key = { _, program -> "gc:${shelf.packageName}:${program.id}" },
                        contentType = { _, _ -> "watch_next_card" },
                    ) { itemIdx, program ->
                        val globalIdx = entries.indexOfFirst { it.second.id == program.id }.coerceAtLeast(0)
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
                                    if (globalIdx == firstVisibleWatchNextIndex && firstContentFocusRequester != null) {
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
                                    if (shelfIdx == 0 && itemIdx < 2) up = previewPlayFocusRequester
                                },
                        )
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
            contentColor = if (scheme.isDay) scheme.onPrimary else Color(0xFF0F172A),
            focusedContainerColor = tokens.focusBg,
            focusedContentColor = tokens.focusText,
            pressedContainerColor = tokens.focusBg,
            pressedContentColor = tokens.focusText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, tokens.border), shape = buttonShape),
            focusedBorder = Border.None,
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = if (ultraLight || !LocalPerformanceProfile.current.enableHeavyShadowsAndGlow) {
                Glow.None
            } else {
                Glow(elevationColor = Color.Black.copy(alpha = 0.45f), elevation = 18.dp)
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
 * Cartão panorâmico tvOS da fila (miniatura + metadados + barra de progresso),
 * com fundo translúcido `card-rest` em repouso e pílula branca luminosa no foco.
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
    val cardShape = RoundedCornerShape(GlassTvOsDimensions.cardRadius)
    var isFocused by remember { mutableStateOf(false) }
    val resolvedArtworkUri = overridePosterUrl?.takeIf { it.isNotBlank() } ?: item.posterUri
    var posterLoadFailed by remember(resolvedArtworkUri) { mutableStateOf(false) }
    val metadataSubtitle = buildItemMetadataSubtitle(item)

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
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
            focusedBorder = Border.None,
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = if (ultraLight || !profile.enableHeavyShadowsAndGlow) {
                Glow.None
            } else {
                Glow(elevationColor = Color.Black.copy(alpha = 0.50f), elevation = 20.dp)
            },
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_CARD,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(if (isPosterMode) 56.dp else 120.dp)
                    .height(if (isPosterMode) 82.dp else 68.dp)
                    .clip(RoundedCornerShape(10.dp))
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
                    io.pureg.launcher.ui.screens.WatchNextArtworkImage(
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
            }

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
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontSize = 15.sp,
                            lineHeight = 19.sp,
                            fontWeight = if (isFocused || isQueueActive) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        color = if (isFocused) tokens.focusText else tokens.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = shelf.appLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (isFocused) tokens.focusText else tokens.textMuted,
                        modifier = Modifier
                            .background(
                                color = if (isFocused) {
                                    tokens.focusText.copy(alpha = 0.10f)
                                } else {
                                    tokens.text.copy(alpha = 0.08f)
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
                            fontFamily = scheme.bodyFont,
                            fontSize = 13.sp,
                        ),
                        color = if (isFocused) tokens.focusSubtext else tokens.textMuted,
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
                            .background(if (isFocused) tokens.focusText.copy(alpha = 0.14f) else tokens.text.copy(alpha = 0.14f)),
                    ) {
                        val barModifier = Modifier
                            .fillMaxWidth(item.progressFraction.coerceIn(0.03f, 1f))
                            .height(5.dp)
                        if (isFocused) {
                            Box(modifier = barModifier.background(tokens.focusText, CircleShape))
                        } else {
                            Box(modifier = barModifier.background(scheme.accent, CircleShape))
                        }
                    }
                }
            }
        }
    }
}
