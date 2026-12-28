package io.pureg.launcher.ui.themes.nothing

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.request.ImageRequest
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.watchnext.WatchNextServiceShelf
import io.pureg.launcher.ui.screens.WatchNextArtworkImage
import io.pureg.launcher.ui.screens.WatchNextPosterAppFallback
import io.pureg.launcher.ui.screens.WatchNextServiceHeaderIcon
import io.pureg.launcher.ui.screens.buildItemMetadataSubtitle
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults

/**
 * Política pura (testável em JVM) da fila Nothing: os primeiros [NothingWatchNextQueuePolicy.HERO_CARD_COUNT]
 * itens da fila real formam o grupo principal; os restantes formam a cauda da fila.
 */
internal object NothingWatchNextQueuePolicy {
    const val HERO_CARD_COUNT = 3

    fun <T> split(entries: List<T>): Pair<List<T>, List<T>> =
        entries.take(HERO_CARD_COUNT) to entries.drop(HERO_CARD_COUNT)
}

/**
 * Ecrã `Continuar a Ver` exclusivo do tema **PureG Nothing**:
 * prateleiras horizontais (`LazyColumn` de `LazyRow`) claramente separadas por serviço,
 * cabeçalhos técnicos monocromáticos (legíveis em Modo Dia e Modo Noite), cartões de
 * altura fixa sem *reflow* no foco e barra de progresso cirúrgica `#D71921`.
 */
@Composable
internal fun NothingWatchNextContent(
    shelves: List<WatchNextServiceShelf>,
    entries: List<Pair<WatchNextServiceShelf, WatchNextProgramItem>>,
    cardFormat: WatchNextCardFormat = WatchNextCardFormat.LANDSCAPE,
    enrichedPosterUrls: Map<String, String> = emptyMap(),
    activeQueueIndex: Int,
    onActiveQueueIndexChange: (Int) -> Unit,
    onProgramFocused: (WatchNextProgramItem) -> Unit,
    onOpenProgram: (WatchNextProgramItem) -> Unit,
    firstContentFocusRequester: FocusRequester?,
    upFocusRequester: FocusRequester?,
    navTitle: String,
    queueTitle: String,
    countLabel: String,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val columnState = rememberLazyListState()
    val firstVisibleShelfIndex by remember(columnState) {
        derivedStateOf { columnState.firstVisibleItemIndex }
    }
    val globalIndexByKey = remember(entries) {
        entries.mapIndexed { idx, (s, p) -> (s.packageName to p.id) to idx }.toMap()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val headerPlateBg = scheme.surfaceContainerLow.copy(alpha = 0.78f)
        NothingSectionHeader(
            title = navTitle,
            titleSp = 22,
            modifier = Modifier
                .padding(start = 48.dp, end = 48.dp, top = 4.dp)
                .then(
                    if (scheme.isDay) {
                        Modifier
                            .background(headerPlateBg, nothingChipShape(scheme))
                            .border(1.dp, scheme.sheetBorder, nothingChipShape(scheme))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    } else {
                        Modifier
                    },
                ),
            endContent = {
                NothingTechChip(text = countLabel)
            },
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp)
                .height(1.dp)
                .background(scheme.dividerSubtle),
        )

        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
        LazyColumn(
            state = columnState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalFadingEdges(
                    topHeight = 18.dp,
                    bottomHeight = if (scheme.isDay) 0.dp else 20.dp,
                    enabled = !ultraLight,
                ),
            contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(
                items = shelves,
                key = { _, shelf -> "nw_shelf:${shelf.packageName}" },
                contentType = { _, _ -> "nothing_service_shelf" },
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
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (shelfIdx > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 48.dp, vertical = 2.dp)
                                .height(1.dp)
                                .background(scheme.dividerSubtle),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = if (scheme.isDay) {
                                Modifier
                                    .background(headerPlateBg, nothingChipShape(scheme))
                                    .border(1.dp, scheme.sheetBorder, nothingChipShape(scheme))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            } else {
                                Modifier
                            },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            WatchNextServiceHeaderIcon(
                                shelf = shelf,
                                sizeDp = 24.dp,
                            )
                            NothingMonoLabel(
                                text = shelf.appLabel.uppercase(),
                                color = scheme.onSurface,
                                fontSizeSp = 13,
                            )
                        }
                        NothingTechChip(text = shelfCountText)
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
                                startWidth = if (canScrollBackward) 34.dp else 8.dp,
                                endWidth = if (canScrollForward) 44.dp else 8.dp,
                                enabled = !ultraLight,
                            ),
                        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        itemsIndexed(
                            items = shelf.items,
                            key = { _, program -> "nw:${shelf.packageName}:${program.id}" },
                            contentType = { _, _ -> "nothing_watch_next_card" },
                        ) { itemIdx, program ->
                            val globalIndex = globalIndexByKey[shelf.packageName to program.id] ?: 0
                            NothingWatchNextCard(
                                item = program,
                                shelf = shelf,
                                cardFormat = cardFormat,
                                overridePosterUrl = enrichedPosterUrls[program.id],
                                isSelected = globalIndex == activeQueueIndex,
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
                                            onActiveQueueIndexChange(globalIndex)
                                            onProgramFocused(program)
                                        }
                                    }
                                    .focusProperties {
                                        if (shelfIdx == 0 && upFocusRequester != null) {
                                            up = upFocusRequester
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

/**
 * Cartão modular da fila Nothing: capa uniforme (com fallback de app), progresso cirúrgico `#D71921`,
 * título dot-matrix em altura fixa e metadados completos (sem saltos de altura ao focar).
 */
@Composable
private fun NothingWatchNextCard(
    item: WatchNextProgramItem,
    shelf: WatchNextServiceShelf,
    cardFormat: WatchNextCardFormat,
    overridePosterUrl: String?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val tokens = rememberNothingDotTokens()
    val context = LocalContext.current
    val profile = LocalPerformanceProfile.current
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = nothingPanelShape(scheme)
    val resolvedArtworkUri = overridePosterUrl?.takeIf { it.isNotBlank() } ?: item.posterUri
    var posterLoadFailed by remember(resolvedArtworkUri) { mutableStateOf(false) }
    val validArtworkUri = resolvedArtworkUri?.takeIf { it.isNotBlank() && !posterLoadFailed }
    val isPoster = cardFormat == WatchNextCardFormat.POSTER
    val metadataSubtitle = buildItemMetadataSubtitle(item).orEmpty()

    val imageRequest = if (validArtworkUri != null) {
        remember(validArtworkUri, isPoster, profile.preferRgb565) {
            val bitmapConfig = if (profile.preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            ImageRequest.Builder(context)
                .data(validArtworkUri)
                .size(if (isPoster) 300 else 480, if (isPoster) 450 else 270)
                .bitmapConfig(bitmapConfig)
                .allowRgb565(profile.preferRgb565)
                .build()
        }
    } else {
        null
    }

    val surface = if (isFocused) tokens.focusSurface else scheme.cardSurface
    val content = if (isFocused) tokens.focusContent else scheme.onSurface
    val muted = if (isFocused) tokens.focusContent.copy(alpha = 0.76f) else scheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = modifier
            .width(if (isPoster) 136.dp else 204.dp)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = surface,
            contentColor = content,
            focusedContainerColor = tokens.focusSurface,
            focusedContentColor = tokens.focusContent,
            pressedContainerColor = tokens.focusSurface,
            pressedContentColor = tokens.focusContent,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = if (isSelected) scheme.selectedBorderWidth else 1.dp,
                    color = if (isSelected) scheme.accent else scheme.sheetBorder,
                ),
                shape = cardShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                shape = cardShape,
            ),
            pressedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                shape = cardShape,
            ),
        ),
        scale = TvFocusDefaults.cardScale(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isPoster) 2f / 3f else 16f / 9f)
                    .background(scheme.surfaceContainer),
            ) {
                if (validArtworkUri != null && imageRequest != null) {
                    WatchNextArtworkImage(
                        imageRequest = imageRequest,
                        contentDescription = item.title,
                        isLandscapeSlot = !isPoster,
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
                            .background(scheme.surfaceContainerHighest.copy(alpha = 0.85f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.coerceIn(0.04f, 1f))
                                .height(4.dp)
                                .background(tokens.focusDot, RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp)),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = item.title.uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp,
                        ),
                        color = content,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isFocused) {
                        DotIndicator(
                            color = tokens.focusDot,
                            sizeDp = 8.dp,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }

                Text(
                    text = metadataSubtitle.ifBlank { " " },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = scheme.labelFont,
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
