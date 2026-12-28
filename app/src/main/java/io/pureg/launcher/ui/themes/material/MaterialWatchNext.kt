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
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val columnState = rememberLazyListState()
    val firstVisibleShelfIndex by remember(columnState) {
        derivedStateOf { columnState.firstVisibleItemIndex }
    }
    val globalIndexByKey = remember(shelves) {
        shelves.flatMap { shelf -> shelf.items.map { shelf.packageName to it.id } }
            .mapIndexed { idx, key -> key to idx }
            .toMap()
    }

    LazyColumn(
        state = columnState,
        modifier = modifier
            .fillMaxWidth()
            .verticalFadingEdges(
                topHeight = 16.dp,
                bottomHeight = if (scheme.isDay) 0.dp else 22.dp,
                enabled = !ultraLight,
            ),
        contentPadding = PaddingValues(top = 10.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(
            items = shelves,
            key = { _, shelf -> "mtl_shelf:${shelf.packageName}" },
            contentType = { _, _ -> "material_service_shelf" },
        ) { shelfIndex, shelf ->
            val rowState = rememberLazyListState()
            val firstVisibleItemIndex by remember(rowState) {
                derivedStateOf { rowState.firstVisibleItemIndex }
            }
            val shelfCountText = if (shelf.items.size == 1) {
                stringResource(io.pureg.launcher.R.string.watch_next_queue_count_one)
            } else {
                stringResource(io.pureg.launcher.R.string.watch_next_queue_count_other, shelf.items.size)
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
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
                                .background(
                                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.76f),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        } else {
                            Modifier
                        },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        io.pureg.launcher.ui.screens.WatchNextServiceHeaderIcon(
                            shelf = shelf,
                            sizeDp = 26.dp,
                        )
                        val headerColor = if (scheme.isDay) scheme.onSurface else androidx.compose.ui.graphics.Color.White
                        val headerShadow = if (scheme.isDay) {
                            null
                        } else {
                            androidx.compose.ui.graphics.Shadow(
                                color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.65f),
                                offset = androidx.compose.ui.geometry.Offset(0f, 2f),
                                blurRadius = 6f,
                            )
                        }
                        Text(
                            text = shelf.appLabel,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 20.sp,
                                shadow = headerShadow,
                            ),
                            color = headerColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val headerCountColor = if (scheme.isDay) scheme.onSurfaceVariant else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.96f)
                    val countBgColor = if (scheme.isDay) {
                        androidx.compose.ui.graphics.Color.White.copy(alpha = 0.76f)
                    } else {
                        androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.42f)
                    }
                    val countShadow = if (scheme.isDay) {
                        null
                    } else {
                        androidx.compose.ui.graphics.Shadow(
                            color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.78f),
                            offset = androidx.compose.ui.geometry.Offset(0f, 1.5f),
                            blurRadius = 6f,
                        )
                    }
                    Text(
                        text = shelfCountText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            shadow = countShadow,
                        ),
                        color = headerCountColor,
                        maxLines = 1,
                        modifier = Modifier
                            .background(countBgColor, androidx.compose.foundation.shape.RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }

                LazyRow(
                    state = rowState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(startWidth = 22.dp, endWidth = 22.dp, enabled = !ultraLight),
                    contentPadding = PaddingValues(horizontal = 48.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    itemsIndexed(
                        items = shelf.items,
                        key = { _, program -> "mtl:${shelf.packageName}:${program.id}" },
                        contentType = { _, _ -> "material_watch_next_card" },
                    ) { itemIndex, program ->
                        val globalIdx = globalIndexByKey[shelf.packageName to program.id] ?: 0
                        val focusModifier = Modifier
                            .then(
                                if (shelfIndex == firstVisibleShelfIndex &&
                                    itemIndex == firstVisibleItemIndex &&
                                    firstContentFocusRequester != null
                                ) {
                                    Modifier.focusRequester(firstContentFocusRequester)
                                } else {
                                    Modifier
                                },
                            )
                            .focusProperties {
                                if (shelfIndex == 0 && upFocusRequester != null) {
                                    up = upFocusRequester
                                }
                            }
                        MaterialWatchNextCard(
                            shelf = shelf,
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
