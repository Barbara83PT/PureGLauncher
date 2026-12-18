package io.pureg.launcher.ui.themes.nothing

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.request.ImageRequest
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.ui.screens.WatchNextArtworkImage
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.watchnext.WatchNextServiceShelf
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults

/**
 * Política pura (testável em JVM) da fila Nothing: os primeiros [NothingWatchNextQueuePolicy.HERO_CARD_COUNT]
 * itens da fila real formam a grelha de cartões modulares; os restantes entram na faixa
 * compacta "próximos na fila". Nenhum item é inventado nem ocultado.
 */
internal object NothingWatchNextQueuePolicy {
    const val HERO_CARD_COUNT = 3

    fun <T> split(entries: List<T>): Pair<List<T>, List<T>> =
        entries.take(HERO_CARD_COUNT) to entries.drop(HERO_CARD_COUNT)
}

/**
 * Ecrã `Continuar a Ver` exclusivo do tema **PureG Nothing** (Stitch `nothing_os_continuar_a_ver`):
 * cabeçalho técnico com ponto cirúrgico + chip mono de contagem real, grelha modular `12.dp`
 * de cartões de fila com barra de progresso `#D71921` e faixa compacta dos itens seguintes.
 * Toda a lógica da fila, enriquecimento TMDB e restauro de foco do `WatchNextScreen` é preservada;
 * cartões são 100% tipográficos (zero bitmaps → Proteção RAM ≤ 2 GB).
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
    gridState: LazyGridState,
    firstVisibleWatchNextIndex: Int,
    firstContentFocusRequester: FocusRequester?,
    upFocusRequester: FocusRequester?,
    navTitle: String,
    queueTitle: String,
    countLabel: String,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val split = remember(entries) { NothingWatchNextQueuePolicy.split(entries) }
    val heroEntries = split.first
    val nextEntries = split.second

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 48.dp, end = 48.dp, top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NothingSectionHeader(
            title = navTitle,
            titleSp = 22,
            modifier = Modifier.padding(top = 4.dp),
            endContent = {
                NothingTechChip(text = countLabel)
            },
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(scheme.dividerSubtle),
        )

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(NothingWatchNextQueuePolicy.HERO_CARD_COUNT),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            shelves.forEachIndexed { shelfIdx, shelf ->
                item(
                    key = "nw_hdr:${shelf.packageName}",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "nothing_service_header",
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = if (shelfIdx == 0) 0.dp else 6.dp),
                    ) {
                        val serviceIconReq = remember(shelf.packageName, shelf.activityName) {
                            io.pureg.launcher.feature.apps.AppIconRequest(
                                packageName = shelf.packageName,
                                activityName = shelf.activityName,
                                preferBanner = false,
                                padNonAdaptiveIcon = true,
                                targetWidthPx = 52,
                                targetHeightPx = 52,
                                preferRgb565 = false,
                            )
                        }
                        coil3.compose.AsyncImage(
                            model = serviceIconReq,
                            contentDescription = shelf.appLabel,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .size(20.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape),
                        )
                        NothingMonoLabel(
                            text = shelf.appLabel.uppercase(),
                            color = scheme.onSurfaceVariant,
                            fontSizeSp = 12,
                        )
                    }
                }
                itemsIndexed(
                    items = shelf.items,
                    key = { _, program -> "nw:${shelf.packageName}:${program.id}" },
                    contentType = { _, _ -> "nothing_watch_next_card" },
                ) { _, program ->
                    val globalIndex = entries.indexOfFirst { it.second.id == program.id }.coerceAtLeast(0)
                    NothingWatchNextCard(
                        item = program,
                        shelf = shelf,
                        cardFormat = cardFormat,
                        overridePosterUrl = enrichedPosterUrls[program.id],
                        isSelected = globalIndex == activeQueueIndex,
                        onClick = { onOpenProgram(program) },
                        modifier = Modifier
                            .then(
                                if (globalIndex == firstVisibleWatchNextIndex && firstContentFocusRequester != null) {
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
                                if (shelfIdx == 0) up = upFocusRequester ?: FocusRequester.Default
                            },
                    )
                }
            }
        }

        if (nextEntries.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NothingMonoLabel(
                    text = queueTitle,
                    color = scheme.onSurfaceVariant,
                    fontSizeSp = 12,
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = nextEntries,
                        key = { pair -> "nwx:${pair.first.packageName}:${pair.second.id}" },
                        contentType = { "nothing_watch_next_chip" },
                    ) { (shelf, program) ->
                        val globalIndex = entries.indexOfFirst { it.second.id == program.id }
                        NothingWatchNextQueueChip(
                            item = program,
                            shelf = shelf,
                            isSelected = globalIndex == activeQueueIndex,
                            onClick = { onOpenProgram(program) },
                            modifier = Modifier.onFocusChanged {
                                if (it.isFocused) {
                                    onActiveQueueIndexChange(globalIndex)
                                    onProgramFocused(program)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

/** Cartão modular da fila Nothing: metadados mono, título dot-matrix e progresso cirúrgico `#D71921`. */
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
    val isLandscapeSlot = cardFormat == WatchNextCardFormat.LANDSCAPE
    val pct = ((item.progressFraction ?: 0f).coerceIn(0f, 1f) * 100).toInt()
    val episodeLabel = if (!item.seasonNumber.isNullOrBlank() && !item.episodeNumber.isNullOrBlank()) {
        stringResource(R.string.watch_next_episode_format, item.seasonNumber, item.episodeNumber)
    } else {
        ""
    }
    val surface = if (isFocused) tokens.focusSurface else scheme.cardSurface
    val content = if (isFocused) tokens.focusContent else scheme.onSurface
    val muted = if (isFocused) tokens.focusContent.copy(alpha = 0.72f) else scheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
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
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (validArtworkUri != null) {
                val bitmapConfig = if (profile.preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
                val imageRequest = remember(validArtworkUri, bitmapConfig, profile.preferRgb565) {
                    ImageRequest.Builder(context)
                        .data(validArtworkUri)
                        .size(480, 270)
                        .bitmapConfig(bitmapConfig)
                        .allowRgb565(profile.preferRgb565)
                        .build()
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(108.dp)
                        .background(scheme.surfaceContainer),
                ) {
                    WatchNextArtworkImage(
                        imageRequest = imageRequest,
                        contentDescription = item.title,
                        isLandscapeSlot = isLandscapeSlot,
                        onError = { posterLoadFailed = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    NothingMonoLabel(
                        text = episodeLabel,
                        color = muted,
                        fontSizeSp = 11,
                    )
                    if (isFocused) {
                        DotIndicator(color = tokens.focusDot, sizeDp = 10.dp)
                    } else {
                        NothingMonoLabel(
                            text = shelf.appLabel,
                            color = muted,
                            fontSizeSp = 11,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = item.title.uppercase(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = scheme.displayFont,
                            fontSize = 16.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                        ),
                        color = content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.progressFraction != null && item.progressFraction > 0f) {
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = scheme.labelFont,
                                fontSize = 12.sp,
                                fontFeatureSettings = "tnum",
                            ),
                            color = muted,
                            maxLines = 1,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(scheme.surfaceContainerHighest, RoundedCornerShape(3.dp)),
                ) {
                    if (item.progressFraction != null && item.progressFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(item.progressFraction.coerceIn(0.03f, 1f))
                                .height(6.dp)
                                .background(tokens.focusDot, RoundedCornerShape(3.dp)),
                        )
                    }
                }
                if (isFocused) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = tokens.focusContent,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.watch_next_resume_button).uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = scheme.displayFont,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            ),
                            color = tokens.focusContent,
                            maxLines = 1,
                        )
                    }
                }
            }
            }
        }
    }
}

/** Chip compacto dos itens seguintes na fila Nothing (8dp, mono técnico, sem pílulas). */
@Composable
private fun NothingWatchNextQueueChip(
    item: WatchNextProgramItem,
    shelf: WatchNextServiceShelf,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val tokens = rememberNothingDotTokens()
    var isFocused by remember { mutableStateOf(false) }
    val chipShape = nothingChipShape(scheme)
    val surface = if (isFocused) tokens.focusSurface else scheme.surfaceContainer
    val content = if (isFocused) tokens.focusContent else scheme.onSurface
    val muted = if (isFocused) tokens.focusContent.copy(alpha = 0.72f) else scheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = modifier
            .widthIn(min = 200.dp, max = 260.dp)
            .heightIn(min = 64.dp)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = chipShape),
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
                shape = chipShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                shape = chipShape,
            ),
            pressedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                shape = chipShape,
            ),
        ),
        scale = TvFocusDefaults.cardScale(isListRow = true),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.title.uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.displayFont,
                        fontSize = 14.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                    ),
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NothingMonoLabel(
                    text = shelf.appLabel,
                    color = muted,
                    fontSizeSp = 11,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = muted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
