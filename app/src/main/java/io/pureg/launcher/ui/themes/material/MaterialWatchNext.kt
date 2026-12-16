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
import androidx.compose.foundation.layout.width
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
    entries: List<Pair<WatchNextServiceShelf, WatchNextProgramItem>>,
    enrichedPosterUrls: Map<String, String>,
    activeQueueIndex: Int,
    sectionTitle: String,
    countLabel: String,
    onActiveQueueIndexChange: (Int) -> Unit,
    onProgramFocused: (WatchNextProgramItem) -> Unit,
    onOpenProgram: (WatchNextProgramItem) -> Unit,
    modifier: Modifier = Modifier,
    upFocusRequester: FocusRequester? = null,
    firstContentFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val listState = rememberLazyListState()
    val firstVisibleIndex by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 24.sp,
                ),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Visible,
            )
            Text(
                text = countLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = scheme.labelFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                ),
                color = scheme.primary,
                maxLines = 1,
            )
        }

        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(
                items = entries,
                key = { _, pair -> "mtl:${pair.first.packageName}:${pair.second.id}" },
            ) { idx, (shelf, program) ->
                val focusModifier = Modifier
                    .then(
                        if (idx == firstVisibleIndex && firstContentFocusRequester != null) {
                            Modifier.focusRequester(firstContentFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                    .focusProperties {
                        if (upFocusRequester != null) up = upFocusRequester
                    }
                MaterialWatchNextCard(
                    shelf = shelf,
                    program = program,
                    overridePosterUrl = enrichedPosterUrls[program.id],
                    isActive = idx == activeQueueIndex,
                    onClick = { onOpenProgram(program) },
                    onFocused = {
                        onActiveQueueIndexChange(idx)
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
    val imageRequest = if (resolvedUri != null) {
        remember(resolvedUri, profile.preferRgb565) {
            val bitmapConfig = if (profile.preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            ImageRequest.Builder(context)
                .data(resolvedUri)
                .size(480, 270)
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
            .width(232.dp)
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
                    .aspectRatio(16f / 9f)
                    .background(scheme.surfaceContainer),
            ) {
                if (resolvedUri != null && imageRequest != null) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = program.title,
                        contentScale = ContentScale.Crop,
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
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = program.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                    ),
                    color = if (isFocused) focusedContent else normalContent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!metadataSubtitle.isNullOrBlank()) {
                    Text(
                        text = metadataSubtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                        ),
                        color = if (isFocused) focusedContent.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Visible,
                    )
                }
            }
        }
    }
}
