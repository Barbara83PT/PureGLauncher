package io.pureg.launcher.ui.themes.material

import android.graphics.Bitmap
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.components.horizontalFadingEdges
import io.pureg.launcher.ui.components.verticalFadingEdges
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.watchnext.WatchNextServiceShelf
import io.pureg.launcher.ui.screens.WatchNextPosterAppFallback
import io.pureg.launcher.ui.screens.buildItemMetadataSubtitle
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Lote 1 — Continuar a Ver Material (LauncherX): secção tonal com fila horizontal de
 * cartões largos 16:9 + barra de progresso. Exclusivo do tema Material.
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
    // Material (ideia2 · Palco Expressivo — Hero Tonal 60/40):
    // Destaque tonal no topo (zero backdrop full-bleed pesado, excelente em 2 GB RAM)
    // com item focado, episódio, barra expressiva 8.dp e CTA Retomar + fila compacta em baixo.
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    if (shelves.isEmpty()) return

    var activeShelfIndex by remember(shelves.size) { mutableStateOf(0) }
    val safeShelfIndex = activeShelfIndex.coerceIn(0, shelves.lastIndex)
    val activeShelf = shelves[safeShelfIndex]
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
    val heroShape = RoundedCornerShape(28.dp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 27.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Hero Card Tonal 58% / 42%
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
                .clip(heroShape)
                .background(scheme.surfaceContainerLow, heroShape),
        ) {
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Surface(
                        onClick = { onOpenProgram(featuredProgram) },
                        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(999.dp)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary,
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
                        modifier = Modifier.focusProperties {
                            if (upFocusRequester != null) up = upFocusRequester
                            if (firstContentFocusRequester != null) down = firstContentFocusRequester
                        },
                    ) {
                        Text(
                            text = stringResource(io.pureg.launcher.R.string.watch_next_resume_button),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = scheme.labelFont,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                        )
                    }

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
                }
            }

            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxSize()
                    .background(scheme.primaryContainer),
            ) {
                val posterUri = enrichedPosterUrls[featuredProgram.id]?.takeIf { it.isNotBlank() } ?: featuredProgram.posterUri
                if (!posterUri.isNullOrBlank()) {
                    val context = LocalContext.current
                    val req = remember(posterUri) {
                        ImageRequest.Builder(context)
                            .data(posterUri)
                            .size(480, 270)
                            .bitmapConfig(Bitmap.Config.RGB_565)
                            .allowRgb565(true)
                            .build()
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = featuredProgram.title,
                        contentScale = ContentScale.Crop,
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

        // 2. Seletor de serviço em pílulas tonais
        if (shelves.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(shelves, key = { _, s -> "mtl_tab:${s.packageName}" }) { sIdx, shelf ->
                    val isActive = sIdx == safeShelfIndex
                    var focused by remember { mutableStateOf(false) }
                    Surface(
                        onClick = { activeShelfIndex = sIdx },
                        modifier = Modifier.onFocusChanged {
                            focused = it.isFocused
                            if (it.isFocused) activeShelfIndex = sIdx
                        },
                        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(999.dp)),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = if (isActive) scheme.primaryContainer else scheme.surfaceContainer,
                            contentColor = if (isActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                            focusedContainerColor = scheme.itemFocusedBg,
                            focusedContentColor = scheme.itemFocusedText,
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

        // 3. Fila compacta de cartões 16:9
        val rowState = rememberLazyListState()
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
                        if (itemIndex == 0 && firstContentFocusRequester != null) {
                            Modifier.focusRequester(firstContentFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                    .focusProperties {
                        if (upFocusRequester != null) up = upFocusRequester
                    }
                MaterialWatchNextCard(
                    shelf = activeShelf,
                    program = program,
                    cardFormat = cardFormat,
                    overridePosterUrl = enrichedPosterUrls[program.id],
                    isActive = globalIdx == activeQueueIndex,
                    onClick = { onOpenProgram(program) },
                    onFocused = {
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
    val imageRequest = if (resolvedUri != null) {
        remember(resolvedUri, isPoster, profile.preferRgb565) {
            val bitmapConfig = if (profile.preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            ImageRequest.Builder(context)
                .data(resolvedUri)
                .size(if (isPoster) 300 else 480, if (isPoster) 450 else 270)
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
            .width(if (isPoster) 132.dp else 196.dp)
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isPoster) 2f / 3f else 16f / 9f)
                    .background(scheme.surfaceContainer),
            ) {
                if (resolvedUri != null && imageRequest != null) {
                    io.pureg.launcher.ui.screens.WatchNextArtworkImage(
                        imageRequest = imageRequest,
                        contentDescription = program.title,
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
                val progress = program.progressFraction
                if (progress != null && progress > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(5.dp)
                            .background(scheme.surfaceContainerHighest),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.coerceIn(0.03f, 1f))
                                .height(5.dp)
                                .background(if (isFocused) focusedContent else scheme.primary),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = program.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        lineHeight = 17.sp,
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
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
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
