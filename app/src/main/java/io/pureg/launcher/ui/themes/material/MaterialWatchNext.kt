package io.pureg.launcher.ui.themes.material

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import io.pureg.launcher.ui.components.horizontalFadingEdges
import io.pureg.launcher.ui.screens.WatchNextArtworkImage
import io.pureg.launcher.ui.screens.WatchNextPosterAppFallback
import io.pureg.launcher.ui.screens.buildItemMetadataSubtitle
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Continuar a Ver exclusivo do tema **PureG Material**:
 * 1. Seletor de serviços de streaming no topo (focado primeiro por `TopBar ↓`);
 * 2. Hero tonal 58/42 sem botão `Retomar` (OK no cartão abre diretamente a app) com arte panorâmica inteira;
 * 3. Fila panorâmica 16:9 limpa com barra de progresso fora da imagem.
 */
@Composable
fun MaterialWatchNextContent(
    shelves: List<WatchNextServiceShelf>,
    cardFormat: WatchNextCardFormat,
    enrichedPosterUrls: Map<String, String>,
    activeQueueIndex: Int,
    onActiveQueueIndexChange: (Int) -> Unit,
    onProgramFocused: (WatchNextProgramItem) -> Unit,
    onOpenProgram: (WatchNextProgramItem) -> Unit,
    modifier: Modifier = Modifier,
    upFocusRequester: FocusRequester? = null,
    firstContentFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    if (shelves.isEmpty()) return

    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val hasMultipleShelves = shelves.size > 1
    var activeShelfIndex by remember(shelves.size) { mutableStateOf(0) }
    val safeShelfIndex = activeShelfIndex.coerceIn(0, shelves.lastIndex)
    val activeShelf = shelves[safeShelfIndex]
    val activeTabFocusRequester = remember { FocusRequester() }
    val firstCardFocusRequester = remember { FocusRequester() }
    val lastFocusedIndexByShelf = remember { androidx.compose.runtime.mutableStateMapOf<String, Int>() }
    val rememberedIndexForShelf = (lastFocusedIndexByShelf[activeShelf.packageName] ?: 0)
        .coerceIn(0, activeShelf.items.lastIndex.coerceAtLeast(0))
    val globalIndexByKey = remember(shelves) {
        shelves.flatMap { shelf -> shelf.items.map { shelf.packageName to it.id } }
            .mapIndexed { idx, key -> key to idx }
            .toMap()
    }
    val allEntries = remember(shelves) {
        shelves.flatMap { shelf -> shelf.items.map { shelf to it } }
    }
    val featuredEntry = allEntries.getOrNull(activeQueueIndex)
        ?: activeShelf.items.firstOrNull()?.let { activeShelf to it }
        ?: return
    val featuredShelf = featuredEntry.first
    val featuredProgram = featuredEntry.second
    val featuredSubtitle = buildItemMetadataSubtitle(featuredProgram).orEmpty()
    val featuredProgress = (featuredProgram.progressFraction ?: 0f).coerceIn(0f, 1f)
    val featuredPercent = (featuredProgress * 100f).toInt()
    val heroShape = RoundedCornerShape(28.dp)

    fun selectShelf(sIdx: Int) {
        activeShelfIndex = sIdx
        val targetShelf = shelves.getOrNull(sIdx) ?: return
        val currentBelongs = allEntries.getOrNull(activeQueueIndex)?.first?.packageName == targetShelf.packageName
        if (!currentBelongs) {
            val firstItem = targetShelf.items.firstOrNull() ?: return
            val firstGlobalIdx = globalIndexByKey[targetShelf.packageName to firstItem.id] ?: return
            onActiveQueueIndexChange(firstGlobalIdx)
            onProgramFocused(firstItem)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 4.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Seletor de serviço de streaming no topo (logo abaixo da TopBar)
        if (hasMultipleShelves) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(shelves, key = { _, s -> "mtl_tab:${s.packageName}" }) { sIdx, shelf ->
                    val isActive = sIdx == safeShelfIndex
                    var focused by remember { mutableStateOf(false) }
                    Surface(
                        onClick = { selectShelf(sIdx) },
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
                                focused = it.isFocused
                                if (it.isFocused) selectShelf(sIdx)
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
                        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(999.dp)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = if (isActive) scheme.primaryContainer else scheme.surfaceContainer,
                            contentColor = if (isActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            focusedContainerColor = scheme.itemFocusedBg,
                            focusedContentColor = scheme.itemFocusedText,
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = Border.None,
                            focusedBorder = Border(
                                border = androidx.compose.foundation.BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                                shape = RoundedCornerShape(999.dp),
                            ),
                        ),
                    ) {
                        Text(
                            text = shelf.appLabel,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = scheme.labelFont,
                                fontWeight = if (isActive || focused) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (focused) scheme.itemFocusedText else if (isActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        // 2. Hero Card Tonal 58% / 42% (sem botão Retomar; arte panorâmica 16:9 sem cortes)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(192.dp)
                .clip(heroShape)
                .background(scheme.surfaceContainerLow, heroShape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = featuredShelf.appLabel.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        ),
                        color = scheme.primary,
                        maxLines = 1,
                    )
                    Text(
                        text = featuredProgram.title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 28.sp,
                            lineHeight = 32.sp,
                        ),
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (featuredSubtitle.isNotBlank()) {
                        Text(
                            text = featuredSubtitle,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = scheme.bodyFont,
                                fontSize = 15.sp,
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(scheme.surfaceContainerHigh),
                    ) {
                        if (featuredProgress > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(featuredProgress.coerceIn(0.05f, 1f))
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(scheme.primary),
                            )
                        }
                    }
                    if (featuredPercent > 0) {
                        Text(
                            text = "$featuredPercent%",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = scheme.labelFont,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Caixa 16:9 exata para evitar corte vertical em capas panorâmicas e usar Fit nas restantes
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(16f / 9f)
                    .background(scheme.surfaceContainer),
            ) {
                val posterUri = enrichedPosterUrls[featuredProgram.id]?.takeIf { it.isNotBlank() } ?: featuredProgram.posterUri
                var heroPosterFailed by remember(posterUri) { mutableStateOf(false) }
                if (!posterUri.isNullOrBlank() && !heroPosterFailed) {
                    val context = LocalContext.current
                    val profile = LocalPerformanceProfile.current
                    val req = remember(posterUri, profile.preferRgb565) {
                        val cfg = if (profile.preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
                        ImageRequest.Builder(context)
                            .data(posterUri)
                            .size(640, 360)
                            .bitmapConfig(cfg)
                            .allowRgb565(profile.preferRgb565)
                            .build()
                    }
                    WatchNextArtworkImage(
                        imageRequest = req,
                        contentDescription = featuredProgram.title,
                        isLandscapeSlot = true,
                        slotAspectRatio = 16f / 9f,
                        onError = { heroPosterFailed = true },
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

        // 3. Fila panorâmica de cartões 16:9 com barra de progresso fora da imagem
        val rowState = rememberLazyListState()
        LaunchedEffect(safeShelfIndex) {
            rowState.scrollToItem(0)
        }
        LazyRow(
            state = rowState,
            modifier = Modifier
                .fillMaxWidth()
                .horizontalFadingEdges(startWidth = 16.dp, endWidth = 20.dp, enabled = !ultraLight),
            contentPadding = PaddingValues(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(
                items = activeShelf.items,
                key = { _, program -> "mtl:${activeShelf.packageName}:${program.id}" },
                contentType = { _, _ -> "material_watch_next_card" },
            ) { itemIndex, program ->
                val globalIdx = globalIndexByKey[activeShelf.packageName to program.id] ?: 0
                val focusModifier = Modifier
                    .then(
                        if (itemIndex == rememberedIndexForShelf) {
                            Modifier.focusRequester(firstCardFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                    .then(
                        if (!hasMultipleShelves && itemIndex == 0 && firstContentFocusRequester != null) {
                            Modifier.focusRequester(firstContentFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                    .focusProperties {
                        up = if (hasMultipleShelves) {
                            activeTabFocusRequester
                        } else {
                            upFocusRequester ?: FocusRequester.Cancel
                        }
                        down = FocusRequester.Cancel
                        if (itemIndex == 0) {
                            applyHorizontalFocus(
                                layoutDirection = layoutDirection,
                                start = FocusRequester.Cancel,
                            )
                        }
                        if (itemIndex == activeShelf.items.lastIndex) {
                            applyHorizontalFocus(
                                layoutDirection = layoutDirection,
                                end = FocusRequester.Cancel,
                            )
                        }
                    }
                MaterialWatchNextCard(
                    shelf = activeShelf,
                    program = program,
                    cardFormat = cardFormat,
                    overridePosterUrl = enrichedPosterUrls[program.id],
                    isActive = globalIdx == activeQueueIndex,
                    onClick = { onOpenProgram(program) },
                    onFocused = {
                        lastFocusedIndexByShelf[activeShelf.packageName] = itemIndex
                        onActiveQueueIndexChange(globalIdx)
                        onProgramFocused(program)
                    },
                    modifier = focusModifier,
                )
            }
        }
    }
}

@Composable
private fun MaterialWatchNextCard(
    shelf: WatchNextServiceShelf,
    program: WatchNextProgramItem,
    cardFormat: WatchNextCardFormat,
    overridePosterUrl: String?,
    isActive: Boolean,
    onClick: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val profile = LocalPerformanceProfile.current
    val context = LocalContext.current
    val ultraLight = profile.ultraLightActive
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val resolvedArtworkUri = overridePosterUrl?.takeIf { it.isNotBlank() } ?: program.posterUri
    var posterLoadFailed by remember(resolvedArtworkUri) { mutableStateOf(false) }
    val metadataSubtitle = buildItemMetadataSubtitle(program)
    val resolvedUri = resolvedArtworkUri?.takeIf { it.isNotBlank() && !posterLoadFailed }
    val isPoster = cardFormat == WatchNextCardFormat.POSTER
    val slotRatio = if (isPoster) 2f / 3f else 16f / 9f
    val imageRequest = if (resolvedUri != null) {
        remember(resolvedUri, isPoster, profile.preferRgb565) {
            val bitmapConfig = if (profile.preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            ImageRequest.Builder(context)
                .data(resolvedUri)
                .size(if (isPoster) 300 else 512, if (isPoster) 450 else 288)
                .bitmapConfig(bitmapConfig)
                .allowRgb565(profile.preferRgb565)
                .build()
        }
    } else {
        null
    }

    val normalBg = scheme.surfaceContainerHigh
    val normalContent = scheme.onSurface
    val focusedBg = scheme.itemFocusedBg
    val focusedContent = scheme.itemFocusedText

    Surface(
        onClick = onClick,
        modifier = modifier
            .width(if (isPoster) 132.dp else 212.dp)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isActive) scheme.surfaceContainerHighest else normalBg,
            contentColor = normalContent,
            focusedContainerColor = focusedBg,
            focusedContentColor = focusedContent,
            pressedContainerColor = focusedBg,
            pressedContentColor = focusedContent,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = androidx.compose.foundation.BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = cardShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Imagem panorâmica 100% limpa (barra de progresso fica fora, por baixo)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(slotRatio)
                    .background(scheme.surfaceContainer),
            ) {
                if (resolvedUri != null && imageRequest != null) {
                    WatchNextArtworkImage(
                        imageRequest = imageRequest,
                        contentDescription = program.title,
                        isLandscapeSlot = !isPoster,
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
            val progress = program.progressFraction
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(scheme.surfaceContainerHighest),
            ) {
                if (progress != null && progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0.03f, 1f))
                            .height(4.dp)
                            .background(if (isFocused) focusedContent else scheme.primary),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = program.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                    ),
                    color = if (isFocused) focusedContent else normalContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!metadataSubtitle.isNullOrBlank()) {
                    Text(
                        text = metadataSubtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 11.sp,
                            lineHeight = 13.sp,
                        ),
                        color = if (isFocused) focusedContent.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
