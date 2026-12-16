package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.media.NowPlayingState
import io.pureg.launcher.ui.theme.LocalGlassPalette
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.topBarCapsuleShapeForTheme
import kotlinx.coroutines.delay

/**
 * Ilha Dinâmica global na barra superior para controlo em tempo real do Spotify
 * e de outros leitores multimédia ativos em qualquer separador da launcher.
 */
@Composable
fun DynamicMediaIsland(
    state: NowPlayingState,
    onPlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenApp: () -> Unit,
    collapsedFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    leftFocusRequester: FocusRequester? = null,
    rightFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    var isExpanded by remember { mutableStateOf(false) }
    var containerHasFocus by remember { mutableStateOf(false) }
    var collapsedFocused by remember { mutableStateOf(false) }

    val playPauseFocusRequester = remember { FocusRequester() }
    val previousFocusRequester = remember { FocusRequester() }
    val nextFocusRequester = remember { FocusRequester() }
    val openAppFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            runCatching { playPauseFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(isExpanded, containerHasFocus) {
        if (isExpanded && !containerHasFocus) {
            // Aguarda um breve instante para evitar fecho durante a troca de foco para os botões internos
            delay(120L)
            if (!containerHasFocus) {
                isExpanded = false
            }
        }
    }

    BackHandler(enabled = isExpanded) {
        isExpanded = false
        runCatching { collapsedFocusRequester.requestFocus() }
    }

    val subtitle = remember(state.artist, state.appLabel) {
        if (state.artist.isNotBlank()) {
            "${state.artist} · ${state.appLabel}"
        } else {
            state.appLabel
        }
    }

    val scheme = LocalPureGVisualScheme.current
    val outerShape = topBarCapsuleShapeForTheme(
        when {
            scheme.profile.isNothing -> MenuThemeMode.NOTHING_OS
            scheme.profile.isGlass -> MenuThemeMode.LIQUID_GLASS
            else -> MenuThemeMode.GOOGLE_TV
        },
    )
    val springSpec = spring<androidx.compose.ui.unit.IntSize>(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMediumLow,
    )
    // Contraste da Ilha: sobre HudSurfaceFocused (cápsula de foco/expandida) o tema Liquid Glass
    // usa o conteúdo de foco do scheme (ex.: antracite sobre cápsula branca); Material e Nothing mantêm alto contraste.
    val isLiquidGlassTheme = scheme.profile.isGlass
    val focusSurfaceTitleColor = if (isLiquidGlassTheme) scheme.itemFocusedText else Color.White
    val focusSurfaceSecondaryColor = if (isLiquidGlassTheme) {
        scheme.itemFocusedText.copy(alpha = 0.78f)
    } else {
        scheme.wallpaperTextMuted
    }

    var lockedCollapsedWidthPx by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .zIndex(if (isExpanded) 20f else 1f)
            .focusGroup()
            .onFocusChanged { containerHasFocus = it.hasFocus }
            .layout { measurable, constraints ->
                if (!isExpanded) {
                    val maxCollapsed = 184.dp.roundToPx().coerceAtMost(constraints.maxWidth)
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = 0, maxWidth = maxCollapsed),
                    )
                    lockedCollapsedWidthPx = placeable.width
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                } else {
                    val maxExpanded = 420.dp.roundToPx()
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = 0, maxWidth = maxExpanded),
                    )
                    val reportedWidth = lockedCollapsedWidthPx.takeIf { it > 0 } ?: 184.dp.roundToPx()
                    layout(reportedWidth, placeable.height) {
                        placeable.placeRelative(reportedWidth - placeable.width, 0)
                    }
                }
            }
            .animateContentSize(animationSpec = springSpec),
    ) {
        val layoutDirection = LocalLayoutDirection.current
        if (!isExpanded) {
            Surface(
                onClick = { isExpanded = true },
                modifier = Modifier
                    .height(40.dp)
                    .widthIn(min = 140.dp, max = 184.dp)
                    .focusRequester(collapsedFocusRequester)
                    .onFocusChanged { collapsedFocused = it.isFocused }
                    .focusProperties {
                        applyHorizontalFocus(
                            layoutDirection = layoutDirection,
                            start = leftFocusRequester,
                            end = rightFocusRequester,
                        )
                        if (downFocusRequester != null) down = downFocusRequester
                    },
                shape = ClickableSurfaceDefaults.shape(shape = outerShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = scheme.hudSurface,
                    contentColor = scheme.onSurface,
                    focusedContainerColor = scheme.hudSurfaceFocused,
                    focusedContentColor = focusSurfaceTitleColor,
                    pressedContainerColor = scheme.hudSurfaceFocused,
                    pressedContentColor = focusSurfaceTitleColor,
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border.None,
                    focusedBorder = Border(
                        border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                        shape = outerShape,
                    ),
                    pressedBorder = Border(
                        border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                        shape = outerShape,
                    ),
                ),
                scale = ClickableSurfaceDefaults.scale(
                    focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    IslandArtwork(
                        artworkUri = state.artworkUri,
                        artworkBitmap = state.artworkBitmap,
                        size = 28.dp,
                        ultraLight = ultraLight,
                        onFocusSurface = collapsedFocused,
                    )
                    Column(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (collapsedFocused) focusSurfaceTitleColor else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                lineHeight = 13.sp,
                            ),
                            color = if (collapsedFocused) focusSurfaceSecondaryColor else scheme.wallpaperTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IslandEqualizerBars(
                        isPlaying = state.isPlaying,
                        animate = !ultraLight,
                        onFocusSurface = collapsedFocused,
                    )
                }
            }
        } else {
            val firstButtonRequester = if (state.canSkipPrevious) {
                previousFocusRequester
            } else {
                playPauseFocusRequester
            }
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .widthIn(min = 320.dp, max = 420.dp)
                    .background(scheme.hudSurfaceFocused, outerShape)
                    .border(scheme.focusBorderWidth, scheme.itemFocusedBorder, outerShape)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IslandArtwork(
                    artworkUri = state.artworkUri,
                    artworkBitmap = state.artworkBitmap,
                    size = 34.dp,
                    ultraLight = ultraLight,
                    onFocusSurface = true,
                )

                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = focusSurfaceTitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 13.sp,
                        ),
                        color = focusSurfaceSecondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.canSkipPrevious) {
                        IslandControlButton(
                            iconRes = R.drawable.ic_skip_previous,
                            contentDescription = stringResource(R.string.now_playing_previous),
                            ultraLight = ultraLight,
                            highlighted = false,
                            onFocusSurface = true,
                            onClick = onSkipPrevious,
                            modifier = Modifier
                                .focusRequester(previousFocusRequester)
                                .focusProperties {
                                    applyHorizontalFocus(
                                        layoutDirection = layoutDirection,
                                        start = leftFocusRequester,
                                        end = playPauseFocusRequester,
                                    )
                                    if (downFocusRequester != null) down = downFocusRequester
                                },
                        )
                    }

                    IslandControlButton(
                        iconRes = if (state.isPlaying) R.drawable.ic_pause else null,
                        iconVector = if (state.isPlaying) null else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) {
                            stringResource(R.string.now_playing_pause)
                        } else {
                            stringResource(R.string.now_playing_play)
                        },
                        ultraLight = ultraLight,
                        highlighted = true,
                        onFocusSurface = true,
                        onClick = onPlayPause,
                        modifier = Modifier
                            .focusRequester(playPauseFocusRequester)
                            .focusProperties {
                                applyHorizontalFocus(
                                    layoutDirection = layoutDirection,
                                    start = if (state.canSkipPrevious) previousFocusRequester else leftFocusRequester,
                                    end = if (state.canSkipNext) nextFocusRequester else openAppFocusRequester,
                                )
                                if (downFocusRequester != null) down = downFocusRequester
                            },
                    )

                    if (state.canSkipNext) {
                        IslandControlButton(
                            iconRes = R.drawable.ic_skip_next,
                            contentDescription = stringResource(R.string.now_playing_next),
                            ultraLight = ultraLight,
                            highlighted = false,
                            onFocusSurface = true,
                            onClick = onSkipNext,
                            modifier = Modifier
                                .focusRequester(nextFocusRequester)
                                .focusProperties {
                                    applyHorizontalFocus(
                                        layoutDirection = layoutDirection,
                                        start = playPauseFocusRequester,
                                        end = openAppFocusRequester,
                                    )
                                    if (downFocusRequester != null) down = downFocusRequester
                                },
                        )
                    }

                    IslandOpenAppButton(
                        label = stringResource(R.string.now_playing_open_app),
                        ultraLight = ultraLight,
                        onFocusSurface = true,
                        onClick = {
                            isExpanded = false
                            onOpenApp()
                        },
                        modifier = Modifier
                            .focusRequester(openAppFocusRequester)
                            .focusProperties {
                                applyHorizontalFocus(
                                    layoutDirection = layoutDirection,
                                    start = if (state.canSkipNext) nextFocusRequester else playPauseFocusRequester,
                                    end = rightFocusRequester,
                                )
                                if (downFocusRequester != null) down = downFocusRequester
                            },
                    )
                }

                // Referência implícita garantida quando canSkipPrevious for usado
                @Suppress("UNUSED_EXPRESSION")
                firstButtonRequester
            }
        }
    }
}

@Composable
private fun IslandArtwork(
    artworkUri: String?,
    artworkBitmap: android.graphics.Bitmap?,
    size: Dp,
    ultraLight: Boolean,
    onFocusSurface: Boolean = false,
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(8.dp)
    // Variante "Branco & Preto": monocromático adaptado ao Dia/Noite; restantes temas mantêm a marca.
    // Sobre a cápsula de foco (clara no Liquid Glass), o conteúdo segue FocusContent.
    val scheme = LocalPureGVisualScheme.current
    val monoPalette = LocalGlassPalette.current
    val isMonoGlass = scheme.profile.isGlass
    val artworkTint = when {
        isMonoGlass && onFocusSurface -> scheme.itemFocusedText
        isMonoGlass -> monoPalette.onGlass
        else -> PureGTokens.BrandCyan
    }
    Surface(
        modifier = Modifier.size(size),
        shape = shape,
        colors = SurfaceDefaults.colors(
            containerColor = if (isMonoGlass) {
                artworkTint.copy(alpha = 0.12f)
            } else {
                PureGTokens.BrandBlue.copy(alpha = 0.28f)
            },
            contentColor = artworkTint,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape),
            contentAlignment = Alignment.Center,
        ) {
            when {
                !artworkUri.isNullOrBlank() -> {
                    val targetPx = if (ultraLight) 64 else 96
                    val request = remember(artworkUri, targetPx) {
                        ImageRequest.Builder(context)
                            .data(artworkUri)
                            .size(targetPx, targetPx)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                artworkBitmap != null -> {
                    val imageBitmap = remember(artworkBitmap) { artworkBitmap.asImageBitmap() }
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                else -> {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_music_note),
                        contentDescription = null,
                        tint = artworkTint,
                        modifier = Modifier.size(size * 0.56f),
                    )
                }
            }
        }
    }
}

@Composable
private fun IslandEqualizerBars(
    isPlaying: Boolean,
    animate: Boolean,
    onFocusSurface: Boolean = false,
) {
    val transition = if (isPlaying && animate) {
        rememberInfiniteTransition(label = "island_eq")
    } else {
        null
    }

    val barFractionStates: List<State<Float>> = if (transition != null) {
        listOf(
            transition.animateFloat(
                initialValue = 0.30f,
                targetValue = 0.92f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 480, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bar0",
            ),
            transition.animateFloat(
                initialValue = 0.88f,
                targetValue = 0.34f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 620, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bar1",
            ),
            transition.animateFloat(
                initialValue = 0.42f,
                targetValue = 1.0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 540, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bar2",
            ),
            transition.animateFloat(
                initialValue = 0.78f,
                targetValue = 0.28f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 430, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "bar3",
            ),
        )
    } else if (isPlaying) {
        listOf(
            rememberUpdatedState(0.55f),
            rememberUpdatedState(0.90f),
            rememberUpdatedState(0.65f),
            rememberUpdatedState(0.80f),
        )
    } else {
        val paused = rememberUpdatedState(0.28f)
        listOf(paused, paused, paused, paused)
    }

    val scheme = LocalPureGVisualScheme.current
    val monoPalette = LocalGlassPalette.current
    val isLiquidGlass = scheme.profile.isGlass
    val focusContentColor = scheme.itemFocusedText
    val barColors = remember(monoPalette, isLiquidGlass, onFocusSurface, focusContentColor) {
        when {
            !isLiquidGlass -> listOf(
                PureGTokens.BrandBlue,
                PureGTokens.BrandCyan,
                PureGTokens.BrandPink,
                PureGTokens.BrandCoral,
            )
            onFocusSurface -> listOf(
                focusContentColor,
                focusContentColor.copy(alpha = 0.85f),
                focusContentColor.copy(alpha = 0.68f),
                focusContentColor.copy(alpha = 0.52f),
            )
            else -> monoPalette.accentSequence
        }
    }

    // Leitura diferida dos State<Float> exclusivamente na fase Draw (drawBehind),
    // evitando recomposição por frame quando há média em reprodução (PERF-12).
    Spacer(
        modifier = Modifier
            .width(19.5.dp)
            .height(16.dp)
            .drawBehind {
                val barW = 3.dp.toPx()
                val gap = 2.5.dp.toPx()
                val radius = CornerRadius(barW * 0.5f, barW * 0.5f)
                val h = size.height
                for (index in barFractionStates.indices) {
                    val fraction = barFractionStates[index].value.coerceIn(0.22f, 1.0f)
                    val barH = h * fraction
                    val x = index * (barW + gap)
                    drawRoundRect(
                        color = barColors[index],
                        topLeft = Offset(x, h - barH),
                        size = Size(barW, barH),
                        cornerRadius = radius,
                    )
                }
            },
    )
}

@Composable
private fun IslandControlButton(
    contentDescription: String,
    ultraLight: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocusSurface: Boolean = false,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val scheme = LocalPureGVisualScheme.current
    val monoPalette = LocalGlassPalette.current
    val isMonoGlass = scheme.profile.isGlass
    // Sobre a cápsula de foco clara do Liquid Glass, conteúdo e contorno passam a FocusContent.
    val onLightFocusSurface = isMonoGlass && onFocusSurface
    val idleContentColor = when {
        onLightFocusSurface -> scheme.itemFocusedText
        isMonoGlass -> monoPalette.onGlass
        else -> Color.White
    }
    val idleBackgroundColor = if (isMonoGlass) {
        idleContentColor.copy(alpha = 0.14f)
    } else {
        Color.White.copy(alpha = 0.14f)
    }
    val focusBorderColor = if (onLightFocusSurface) {
        scheme.itemFocusedText.copy(alpha = 0.45f)
    } else {
        Color.White
    }
    val highlightedBackground = if (onLightFocusSurface) {
        scheme.itemFocusedText.copy(alpha = 0.12f)
    } else {
        scheme.itemFocusedBg
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .size(32.dp)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = idleContentColor,
            focusedContainerColor = Color.Transparent,
            focusedContentColor = idleContentColor,
            pressedContainerColor = Color.Transparent,
            pressedContentColor = idleContentColor,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = BorderStroke(2.dp, focusBorderColor),
                shape = CircleShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else 1.08f,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    when {
                        highlighted || isFocused -> Modifier.background(highlightedBackground, CircleShape)
                        else -> Modifier.background(idleBackgroundColor, CircleShape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            val iconTint = if (highlighted || isFocused) scheme.itemFocusedText else idleContentColor
            if (iconRes != null) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = contentDescription,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp),
                )
            } else if (iconVector != null) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = contentDescription,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun IslandOpenAppButton(
    label: String,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onFocusSurface: Boolean = false,
) {
    val scheme = LocalPureGVisualScheme.current
    val monoPalette = LocalGlassPalette.current
    val isMonoGlass = scheme.profile.isGlass
    // Sobre a cápsula de foco clara do Liquid Glass, o conteúdo em repouso passa a FocusContent.
    val onLightFocusSurface = isMonoGlass && onFocusSurface
    val idleContentColor = when {
        onLightFocusSurface -> scheme.itemFocusedText
        isMonoGlass -> monoPalette.onGlass
        else -> Color.White
    }
    val focusedBorderColor = if (onLightFocusSurface) {
        scheme.itemFocusedText.copy(alpha = 0.45f)
    } else {
        Color.White
    }
    Surface(
        onClick = onClick,
        modifier = modifier.height(32.dp),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isMonoGlass) idleContentColor.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.14f),
            contentColor = idleContentColor,
            focusedContainerColor = if (isMonoGlass) monoPalette.focusPill else PureGTokens.BrandBlue,
            focusedContentColor = if (isMonoGlass) monoPalette.onFocusPill else Color.White,
            pressedContainerColor = if (isMonoGlass) monoPalette.focusPill else PureGTokens.BrandBlue,
            pressedContentColor = if (isMonoGlass) monoPalette.onFocusPill else Color.White,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, focusedBorderColor),
                shape = CircleShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else 1.04f,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
