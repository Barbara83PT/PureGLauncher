package io.pureg.launcher.ui.themes.nothing

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.watchnext.WatchNextServiceShelf
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.verticalFadingEdges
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
 * 1. Tabs horizontais de serviços `01–N` no topo (focado primeiro por `TopBar ↓`);
 * 2. Split Editorial 42/58 abaixo:
 *    - Esquerda = Inspetor / Ficha Técnica sem botão `OK · RETOMAR`, com capa panorâmica 16:9 sem cortes;
 *    - Direita = lista indexada `01–N` em blocos mate com divisórias `1.dp` (`OK` abre diretamente a app).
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
    val tokens = rememberNothingDotTokens()
    val panelShape = nothingPanelShape(scheme)
    val chipShape = nothingChipShape(scheme)
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    if (shelves.isEmpty()) return

    val hasMultipleShelves = shelves.size > 1
    var activeShelfIndex by remember(shelves.size) { mutableStateOf(0) }
    val activeTabFocusRequester = remember { FocusRequester() }
    val firstRowFocusRequester = remember { FocusRequester() }
    val safeShelfIndex = activeShelfIndex.coerceIn(0, shelves.lastIndex)
    val activeShelf = shelves[safeShelfIndex]
    val shelfItems = activeShelf.items
    val lastFocusedIndexByShelf = remember { androidx.compose.runtime.mutableStateMapOf<String, Int>() }
    val rememberedIndexForShelf = (lastFocusedIndexByShelf[activeShelf.packageName] ?: 0)
        .coerceIn(0, shelfItems.lastIndex.coerceAtLeast(0))
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val globalIndexByKey = remember(entries) {
        entries.mapIndexed { idx, (s, p) -> (s.packageName to p.id) to idx }.toMap()
    }
    val selectedEntry = entries.getOrNull(activeQueueIndex)
        ?: shelfItems.firstOrNull()?.let { activeShelf to it }
    val listState = rememberLazyListState()

    LaunchedEffect(safeShelfIndex) {
        listState.scrollToItem(0)
        val firstItem = activeShelf.items.firstOrNull() ?: return@LaunchedEffect
        val firstGlobalIdx = globalIndexByKey[activeShelf.packageName to firstItem.id] ?: return@LaunchedEffect
        if (entries.getOrNull(activeQueueIndex)?.first?.packageName != activeShelf.packageName) {
            onActiveQueueIndexChange(firstGlobalIdx)
            onProgramFocused(firstItem)
        }
    }
    val featuredShelf = selectedEntry?.first ?: activeShelf
    val featuredItem = selectedEntry?.second ?: shelfItems.first()
    val featuredProgress = (featuredItem.progressFraction ?: 0f).coerceIn(0f, 1f)
    val featuredPercent = (featuredProgress * 100f).toInt()
    val featuredIdxInShelf = shelfItems.indexOfFirst { it.id == featuredItem.id }.let { if (it >= 0) it + 1 else 1 }
    val featuredSubtitle = buildItemMetadataSubtitle(featuredItem).orEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 4.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Seletor horizontal de serviços no topo (logo abaixo da TopBar)
        if (hasMultipleShelves) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(shelves, key = { _, s -> "ntab:${s.packageName}" }) { idx, shelf ->
                    val isActive = idx == safeShelfIndex
                    var tabFocused by remember { mutableStateOf(false) }
                    Surface(
                        onClick = { activeShelfIndex = idx },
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
                                if (it.isFocused) activeShelfIndex = idx
                            }
                            .focusProperties {
                                if (upFocusRequester != null) up = upFocusRequester
                                down = firstRowFocusRequester
                                if (idx == 0) left = FocusRequester.Cancel
                                if (idx == shelves.lastIndex) right = FocusRequester.Cancel
                            },
                        shape = ClickableSurfaceDefaults.shape(shape = chipShape),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = if (isActive) scheme.surfaceContainerHigh else scheme.surfaceContainer,
                            contentColor = if (isActive) scheme.onSurface else scheme.onSurfaceVariant,
                            focusedContainerColor = tokens.focusSurface,
                            focusedContentColor = tokens.focusContent,
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(
                                BorderStroke(1.dp, if (isActive) tokens.focusDot else scheme.sheetBorder),
                                shape = chipShape,
                            ),
                            focusedBorder = Border(
                                BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                                shape = chipShape,
                            ),
                        ),
                        scale = TvFocusDefaults.cardScale(isListRow = true),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "${String.format("%02d", idx + 1)} ${shelf.appLabel.uppercase()}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = scheme.labelFont,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (tabFocused) tokens.focusContent else if (isActive) scheme.onSurface else scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // 2. Split Editorial 42/58
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Bloco Esquerdo (42%): Inspetor / Ficha Técnica sem botão OK · RETOMAR
            Column(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxSize()
                    .background(scheme.sheetSurface, panelShape)
                    .border(1.dp, scheme.sheetBorder, panelShape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DotIndicator(color = tokens.focusDot, sizeDp = 8.dp)
                        NothingMonoLabel(
                            text = "${String.format("%02d", featuredIdxInShelf)} // ${featuredShelf.appLabel}",
                            color = scheme.onSurfaceVariant,
                            fontSizeSp = 11,
                        )
                    }

                    Text(
                        text = featuredItem.title.uppercase(),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontSize = 22.sp,
                            lineHeight = 25.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp,
                        ),
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    val cleanSubtitle = featuredSubtitle.takeIf { it.isNotBlank() && it != "$featuredPercent%" }
                    if (cleanSubtitle != null) {
                        NothingMonoLabel(
                            text = cleanSubtitle,
                            color = scheme.onSurfaceVariant,
                            fontSizeSp = 11,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(scheme.dividerSubtle),
                    )

                    // Arte panorâmica 16:9 sem cortes em cima/baixo (espaço libertado pela remoção do Retomar)
                    val posterUri = enrichedPosterUrls[featuredItem.id]?.takeIf { it.isNotBlank() } ?: featuredItem.posterUri
                    var posterFailed by remember(posterUri) { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(scheme.surfaceContainer, chipShape)
                            .border(1.dp, scheme.sheetBorder, chipShape),
                    ) {
                        if (!posterUri.isNullOrBlank() && !posterFailed) {
                            val context = LocalContext.current
                            val profile = LocalPerformanceProfile.current
                            val req = remember(posterUri, profile.preferRgb565) {
                                val cfg = if (profile.preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
                                ImageRequest.Builder(context)
                                    .data(posterUri)
                                    .size(560, 315)
                                    .bitmapConfig(cfg)
                                    .allowRgb565(profile.preferRgb565)
                                    .build()
                            }
                            WatchNextArtworkImage(
                                imageRequest = req,
                                contentDescription = featuredItem.title,
                                isLandscapeSlot = true,
                                slotAspectRatio = 16f / 9f,
                                onError = { posterFailed = true },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            WatchNextPosterAppFallback(
                                packageName = featuredShelf.packageName,
                                activityName = featuredShelf.activityName,
                                appLabel = featuredShelf.appLabel,
                                hasTvBanner = featuredShelf.hasTvBanner,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        NothingMonoLabel(
                            text = countLabel,
                            color = scheme.onSurfaceVariant,
                            fontSizeSp = 11,
                        )
                        Text(
                            text = "$featuredPercent%",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = scheme.labelFont,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = scheme.onSurface,
                            maxLines = 1,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(scheme.surfaceContainerHighest),
                    ) {
                        if (featuredProgress > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(featuredProgress.coerceIn(0.04f, 1f))
                                    .height(4.dp)
                                    .background(tokens.focusDot),
                            )
                        }
                    }
                }
            }

            // Bloco Direito (58%): Fila Indexada 01–N
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxSize()
                    .background(scheme.sheetSurface, panelShape)
                    .border(1.dp, scheme.sheetBorder, panelShape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WatchNextServiceHeaderIcon(shelf = activeShelf, sizeDp = 22.dp)
                        NothingMonoLabel(text = activeShelf.appLabel, color = scheme.onSurface, fontSizeSp = 13)
                    }
                    NothingMonoLabel(text = "01–${String.format("%02d", shelfItems.size)}", fontSizeSp = 11)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(scheme.dividerSubtle),
                )

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalFadingEdges(
                            topHeight = 10.dp,
                            bottomHeight = if (scheme.isDay) 0.dp else 14.dp,
                            enabled = !ultraLight,
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(
                        items = shelfItems,
                        key = { _, program -> "nw_row:${activeShelf.packageName}:${program.id}" },
                    ) { itemIdx, program ->
                        val globalIndex = globalIndexByKey[activeShelf.packageName to program.id] ?: 0
                        val isSelected = globalIndex == activeQueueIndex
                        val progress = (program.progressFraction ?: 0f).coerceIn(0f, 1f)
                        val pct = (progress * 100f).toInt()
                        val rowSubtitle = buildItemMetadataSubtitle(program).orEmpty()
                        var rowFocused by remember { mutableStateOf(false) }

                        Surface(
                            onClick = { onOpenProgram(program) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (itemIdx == rememberedIndexForShelf) {
                                        Modifier.focusRequester(firstRowFocusRequester)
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
                                    rowFocused = it.isFocused
                                    if (it.isFocused) {
                                        lastFocusedIndexByShelf[activeShelf.packageName] = itemIdx
                                        onActiveQueueIndexChange(globalIndex)
                                        onProgramFocused(program)
                                    }
                                }
                                .focusProperties {
                                    applyHorizontalFocus(
                                        layoutDirection = layoutDirection,
                                        start = FocusRequester.Cancel,
                                        end = FocusRequester.Cancel,
                                    )
                                    if (itemIdx == 0) {
                                        up = if (hasMultipleShelves) {
                                            activeTabFocusRequester
                                        } else {
                                            upFocusRequester ?: FocusRequester.Cancel
                                        }
                                    }
                                    if (itemIdx == shelfItems.lastIndex) {
                                        down = FocusRequester.Cancel
                                    }
                                },
                            shape = ClickableSurfaceDefaults.shape(shape = chipShape),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = if (isSelected) scheme.surfaceContainerHigh else scheme.surfaceContainer,
                                contentColor = scheme.onSurface,
                                focusedContainerColor = tokens.focusSurface,
                                focusedContentColor = tokens.focusContent,
                                pressedContainerColor = tokens.focusSurface,
                                pressedContentColor = tokens.focusContent,
                            ),
                            border = ClickableSurfaceDefaults.border(
                                border = Border(
                                    BorderStroke(1.dp, if (isSelected) tokens.focusDot else scheme.sheetBorder),
                                    shape = chipShape,
                                ),
                                focusedBorder = Border(
                                    BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                                    shape = chipShape,
                                ),
                            ),
                            scale = TvFocusDefaults.cardScale(isListRow = true),
                        ) {
                            val fg = if (rowFocused) tokens.focusContent else scheme.onSurface
                            val muted = if (rowFocused) tokens.focusContent.copy(alpha = 0.72f) else scheme.onSurfaceVariant
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = String.format("%02d", itemIdx + 1),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = scheme.labelFont,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = muted,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = program.title.uppercase(),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = scheme.headlineFont,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = fg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (rowSubtitle.isNotBlank()) {
                                        Text(
                                            text = rowSubtitle.uppercase(),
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
                                if (rowFocused) {
                                    DotIndicator(color = tokens.focusDot, sizeDp = 7.dp)
                                }
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = scheme.labelFont,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = fg,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
