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
    // Instrumento de Sala (ideia2 · Split Editorial 42/58):
    // Esquerda = ficha técnica ampliada do programa focado (IDX, serviço, episódio, %, barra #D71921 e OK RETOMAR).
    // Direita = seletor seco de serviço + lista indexada 01–N em blocos mate com divisórias 1.dp.
    val scheme = LocalPureGVisualScheme.current
    val tokens = rememberNothingDotTokens()
    val panelShape = nothingPanelShape(scheme)
    val chipShape = nothingChipShape(scheme)
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    if (shelves.isEmpty()) return

    var activeShelfIndex by remember(shelves.size) { mutableStateOf(0) }
    val safeShelfIndex = activeShelfIndex.coerceIn(0, shelves.lastIndex)
    val activeShelf = shelves[safeShelfIndex]
    val shelfItems = activeShelf.items
    val globalIndexByKey = remember(entries) {
        entries.mapIndexed { idx, (s, p) -> (s.packageName to p.id) to idx }.toMap()
    }
    val selectedEntry = entries.getOrNull(activeQueueIndex)
        ?: shelfItems.firstOrNull()?.let { activeShelf to it }
    val featuredShelf = selectedEntry?.first ?: activeShelf
    val featuredItem = selectedEntry?.second ?: shelfItems.first()
    val featuredProgress = (featuredItem.progressFraction ?: 0f).coerceIn(0f, 1f)
    val featuredPercent = (featuredProgress * 100f).toInt()
    val featuredIdxInShelf = shelfItems.indexOfFirst { it.id == featuredItem.id }.let { if (it >= 0) it + 1 else 1 }
    val featuredSubtitle = buildItemMetadataSubtitle(featuredItem).orEmpty()

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 6.dp, bottom = 27.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Bloco Esquerdo (42%): Inspetor / Ficha Técnica
        Column(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxSize()
                .background(scheme.sheetSurface, panelShape)
                .border(1.dp, scheme.sheetBorder, panelShape)
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        fontSize = 26.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp,
                    ),
                    color = scheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )

                if (featuredSubtitle.isNotBlank()) {
                    NothingMonoLabel(
                        text = featuredSubtitle,
                        color = scheme.onSurfaceVariant,
                        fontSizeSp = 12,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(scheme.dividerSubtle),
                )

                // Arte compacta do programa em foco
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
                                .size(480, 270)
                                .bitmapConfig(cfg)
                                .allowRgb565(profile.preferRgb565)
                                .build()
                        }
                        WatchNextArtworkImage(
                            imageRequest = req,
                            contentDescription = featuredItem.title,
                            isLandscapeSlot = true,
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

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            fontSize = 28.sp,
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

                Surface(
                    onClick = { onOpenProgram(featuredItem) },
                    shape = ClickableSurfaceDefaults.shape(shape = chipShape),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = tokens.focusSurface,
                        contentColor = tokens.focusContent,
                        focusedContainerColor = tokens.focusSurface,
                        focusedContentColor = tokens.focusContent,
                    ),
                    border = ClickableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, tokens.focusRing), shape = chipShape),
                        focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, tokens.focusDot), shape = chipShape),
                    ),
                    scale = TvFocusDefaults.cardScale(isListRow = true),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "OK · ${stringResource(R.string.watch_next_resume_button).uppercase()}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = scheme.headlineFont,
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

        // 2. Bloco Direito (58%): Tabs de Serviço + Fila Indexada 01–N
        Column(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxSize()
                .background(scheme.sheetSurface, panelShape)
                .border(1.dp, scheme.sheetBorder, panelShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (shelves.size > 1) {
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
                                .onFocusChanged {
                                    tabFocused = it.isFocused
                                    if (it.isFocused) activeShelfIndex = idx
                                }
                                .focusProperties {
                                    if (upFocusRequester != null) up = upFocusRequester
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
            } else {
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
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(scheme.dividerSubtle),
            )

            val listState = rememberLazyListState()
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
                                if (itemIdx == 0 && firstContentFocusRequester != null) {
                                    Modifier.focusRequester(firstContentFocusRequester)
                                } else {
                                    Modifier
                                },
                            )
                            .onFocusChanged {
                                rowFocused = it.isFocused
                                if (it.isFocused) {
                                    onActiveQueueIndexChange(globalIndex)
                                    onProgramFocused(program)
                                }
                            }
                            .focusProperties {
                                if (itemIdx == 0 && shelves.size <= 1 && upFocusRequester != null) {
                                    up = upFocusRequester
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
