package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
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
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalGlassPalette
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.topBarCapsuleShapeForTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.delay

internal fun shouldAutoCollapseExpandedIsland(
    isExpanded: Boolean,
    containerHasFocus: Boolean,
    initialFocusAttempted: Boolean,
): Boolean = isExpanded && initialFocusAttempted && !containerHasFocus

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
    onOpenApp: () -> Boolean,
    collapsedFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    leftFocusRequester: FocusRequester? = null,
    rightFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    onExpandedChanged: (Boolean) -> Unit = {},
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    var isExpanded by remember { mutableStateOf(false) }
    var containerHasFocus by remember { mutableStateOf(false) }
    var collapsedFocused by remember { mutableStateOf(false) }
    var initialExpandFocusAttempted by remember { mutableStateOf(false) }

    val playPauseFocusRequester = remember { FocusRequester() }
    val previousFocusRequester = remember { FocusRequester() }
    val nextFocusRequester = remember { FocusRequester() }
    val openAppFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isExpanded) {
        onExpandedChanged(isExpanded)
        if (isExpanded) {
            initialExpandFocusAttempted = false
            // Aguarda um frame para garantir que os controlos expandidos estão anexados antes de pedir foco.
            withFrameNanos { }
            runCatching { playPauseFocusRequester.requestFocus() }
            initialExpandFocusAttempted = true
        } else {
            initialExpandFocusAttempted = false
        }
    }

    LaunchedEffect(isExpanded, containerHasFocus, initialExpandFocusAttempted) {
        if (shouldAutoCollapseExpandedIsland(isExpanded, containerHasFocus, initialExpandFocusAttempted)) {
            // Aguarda um breve instante para evitar fecho durante a troca de foco para os botões internos
            delay(120L)
            if (shouldAutoCollapseExpandedIsland(isExpanded, containerHasFocus, initialExpandFocusAttempted)) {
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

    // Relógio linear único partilhado entre título e subtítulo (zero drift e pausa imediata em ON_STOP).
    // O State<Float> é passado por referência para ser lido apenas em graphicsLayer / drawWithCache.
    val lifecycleOwner = LocalLifecycleOwner.current
    val trackKey = remember(state.title, subtitle) { state.title to subtitle }
    val marqueeScrollSeconds = remember { mutableFloatStateOf(0f) }
    var lastMarqueeTrackKey by remember { mutableStateOf<Pair<String, String>?>(null) }
    var marqueeInitialPauseDone by remember { mutableStateOf(false) }
    val shouldRunMarquee = state.isPlaying && !ultraLight

    LaunchedEffect(trackKey, shouldRunMarquee, lifecycleOwner) {
        if (shouldResetMarqueeOnTrackChange(lastMarqueeTrackKey, trackKey)) {
            lastMarqueeTrackKey = trackKey
            marqueeScrollSeconds.floatValue = 0f
            marqueeInitialPauseDone = false
        }
        if (!shouldRunMarquee) {
            marqueeScrollSeconds.floatValue = 0f
            marqueeInitialPauseDone = false
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (!marqueeInitialPauseDone) {
                delay(MARQUEE_INITIAL_PAUSE_MS)
                marqueeInitialPauseDone = true
            }
            var lastNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    if (lastNanos == 0L) {
                        lastNanos = frameNanos
                    } else {
                        val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
                        lastNanos = frameNanos
                        marqueeScrollSeconds.floatValue += dtSec
                    }
                }
            }
        }
    }

    val scheme = LocalPureGVisualScheme.current
    val isMaterial = scheme.profile.isMaterial
    val isNothing = scheme.profile.isNothing
    // Material (ideia1): pílula tonal contínua 999dp; Nothing (ideia2): bloco técnico mate 8dp com borda 1dp;
    // Glass: preservado intacto com a Cápsula Única tvOS.
    val outerShape = if (isNothing) {
        RoundedCornerShape(8.dp)
    } else {
        topBarCapsuleShapeForTheme(
            when {
                scheme.profile.isGlass -> MenuThemeMode.LIQUID_GLASS
                else -> MenuThemeMode.GOOGLE_TV
            },
        )
    }
    val collapsedContainerColor = when {
        isMaterial -> scheme.surfaceContainerLow.copy(alpha = 0.88f)
        isNothing -> scheme.surfaceContainerLow
        else -> scheme.hudSurface
    }
    val collapsedBorder = if (isNothing) {
        Border(
            border = BorderStroke(1.dp, scheme.outline),
            shape = outerShape,
        )
    } else {
        Border.None
    }
    val collapsedHeight = when {
        isMaterial -> 48.dp
        isNothing -> 38.dp
        else -> 40.dp
    }
    val springSpec = spring<androidx.compose.ui.unit.IntSize>(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMediumLow,
    )
    // Contraste da Ilha: usa os tokens de foco do tema ativo para garantir
    // contraste consistente sobre hudSurfaceFocused em Material, Glass e Nothing (Dia/Noite).
    val focusSurfaceTitleColor = scheme.itemFocusedText
    val focusSurfaceSecondaryColor = scheme.focusSubtext

    var lockedCollapsedWidthPx by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .zIndex(if (isExpanded) 20f else 1f)
            .focusGroup()
            .onFocusChanged { containerHasFocus = it.hasFocus }
            .layout { measurable, constraints ->
                if (!isExpanded) {
                    val maxCollapsed = 220.dp.roundToPx().coerceAtMost(constraints.maxWidth)
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = 0, maxWidth = maxCollapsed),
                    )
                    lockedCollapsedWidthPx = placeable.width
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                } else {
                    val maxExpanded = 420.dp.roundToPx().coerceAtMost(constraints.maxWidth)
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = 0, maxWidth = maxExpanded),
                    )
                    // Reporta a largura real expandida para nunca invadir as abas da barra superior.
                    layout(placeable.width, placeable.height) {
                        placeable.placeRelative(0, 0)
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
                    .height(collapsedHeight)
                    .widthIn(min = 156.dp, max = 220.dp)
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
                    containerColor = collapsedContainerColor,
                    contentColor = scheme.onSurface,
                    focusedContainerColor = scheme.hudSurfaceFocused,
                    focusedContentColor = focusSurfaceTitleColor,
                    pressedContainerColor = scheme.hudSurfaceFocused,
                    pressedContentColor = focusSurfaceTitleColor,
                ),
                border = ClickableSurfaceDefaults.border(
                    border = collapsedBorder,
                    focusedBorder = Border(
                        border = BorderStroke(if (isNothing) 1.5.dp else scheme.focusBorderWidth, scheme.itemFocusedBorder),
                        shape = outerShape,
                    ),
                    pressedBorder = Border(
                        border = BorderStroke(if (isNothing) 1.5.dp else scheme.focusBorderWidth, scheme.itemFocusedBorder),
                        shape = outerShape,
                    ),
                ),
                scale = ClickableSurfaceDefaults.scale(
                    focusedScale = if (ultraLight || isNothing) 1.0f else scheme.focusScaleLine,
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
                        SmoothGpuMarqueeText(
                            text = state.title,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = if (collapsedFocused) focusSurfaceTitleColor else scheme.onSurface,
                            shouldMarquee = shouldRunMarquee,
                            scrollSecondsState = marqueeScrollSeconds,
                        )
                        SmoothGpuMarqueeText(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                lineHeight = 14.sp,
                            ),
                            color = if (collapsedFocused) focusSurfaceSecondaryColor else scheme.onSurfaceVariant,
                            shouldMarquee = shouldRunMarquee,
                            scrollSecondsState = marqueeScrollSeconds,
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
                    SmoothGpuMarqueeText(
                        text = state.title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = focusSurfaceTitleColor,
                        shouldMarquee = shouldRunMarquee,
                        scrollSecondsState = marqueeScrollSeconds,
                    )
                    SmoothGpuMarqueeText(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 14.sp,
                        ),
                        color = focusSurfaceSecondaryColor,
                        shouldMarquee = shouldRunMarquee,
                        scrollSecondsState = marqueeScrollSeconds,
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
                            val launched = onOpenApp()
                            isExpanded = false
                            if (!launched) {
                                collapsedFocusRequester.requestFocusAfterDismiss()
                            }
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
        else -> scheme.primary
    }
    Surface(
        modifier = Modifier.size(size),
        shape = shape,
        colors = SurfaceDefaults.colors(
            containerColor = if (isMonoGlass) {
                artworkTint.copy(alpha = 0.12f)
            } else {
                scheme.primary.copy(alpha = 0.22f)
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

internal const val MARQUEE_GAP_DP = 48f
internal const val MARQUEE_VELOCITY_DP_PER_SEC = 32f
internal const val MARQUEE_FADE_EDGE_DP = 14f
internal const val MARQUEE_INITIAL_PAUSE_MS = 1500L

internal data class MarqueeLoopSpec(
    val shouldScroll: Boolean,
    val cycleDistancePx: Float,
    val gapPx: Float,
)

internal fun shouldResetMarqueeOnTrackChange(
    previousTrackKey: Pair<String, String>?,
    currentTrackKey: Pair<String, String>,
): Boolean = previousTrackKey != currentTrackKey

internal fun computeMarqueeLoopSpec(
    textWidthPx: Int,
    containerWidthPx: Int,
    gapPx: Float,
): MarqueeLoopSpec {
    if (textWidthPx <= 0 || containerWidthPx <= 0 || textWidthPx <= containerWidthPx) {
        return MarqueeLoopSpec(
            shouldScroll = false,
            cycleDistancePx = 0f,
            gapPx = 0f,
        )
    }
    val safeGap = gapPx.coerceAtLeast(0f)
    return MarqueeLoopSpec(
        shouldScroll = true,
        cycleDistancePx = textWidthPx.toFloat() + safeGap,
        gapPx = safeGap,
    )
}

internal fun computeMarqueeOffsetPx(
    elapsedScrollSeconds: Float,
    velocityPxPerSec: Float,
    cycleDistancePx: Float,
): Float {
    if (cycleDistancePx <= 0f || velocityPxPerSec <= 0f || elapsedScrollSeconds <= 0f) {
        return 0f
    }
    val raw = (elapsedScrollSeconds * velocityPxPerSec) % cycleDistancePx
    return if (raw < 0f) raw + cycleDistancePx else raw
}

internal fun computeMarqueeFadeProgress(
    offsetPx: Float,
    fadeEdgePx: Float,
): Float {
    if (fadeEdgePx <= 0f || offsetPx <= 0f) return 0f
    return (offsetPx / fadeEdgePx).coerceIn(0f, 1f)
}

private class MarqueeLayoutStateHolder(
    var spec: MarqueeLoopSpec = MarqueeLoopSpec(
        shouldScroll = false,
        cycleDistancePx = 0f,
        gapPx = 0f,
    ),
)

internal const val EQUALIZER_BAR_COUNT = 4
internal const val EQUALIZER_MIN_FRACTION = 0.22f
internal const val EQUALIZER_MAX_FRACTION = 1.0f

internal val EQUALIZER_PAUSED_FRACTIONS = floatArrayOf(0.22f, 0.28f, 0.25f, 0.22f)
internal val EQUALIZER_ULTRA_LIGHT_PLAYING_FRACTIONS = floatArrayOf(0.48f, 0.86f, 0.62f, 0.74f)

private const val TWO_PI = 2.0 * PI
private const val EQUALIZER_SMOOTH_RATE = 14.0
private const val EQUALIZER_SETTLE_DURATION_MS = 280L

private data class OrganicBarHarmonics(
    val freqAHz: Double,
    val freqBHz: Double,
    val phaseARad: Double,
    val phaseBRad: Double,
    val weightA: Double,
    val weightB: Double,
    val baseLevel: Double,
    val swingAmplitude: Double,
)

/**
 * Parâmetros multi-harmónicos com pares de frequências não-múltiplas (incomensuráveis)
 * por barra para evitar ciclos curtos previsíveis, sem necessitar de `RECORD_AUDIO`.
 */
private val ORGANIC_BAR_HARMONICS = arrayOf(
    OrganicBarHarmonics(
        freqAHz = 1.31,
        freqBHz = 2.13,
        phaseARad = 0.0,
        phaseBRad = 0.9,
        weightA = 0.62,
        weightB = 0.38,
        baseLevel = 0.56,
        swingAmplitude = 0.38,
    ),
    OrganicBarHarmonics(
        freqAHz = 1.73,
        freqBHz = 2.89,
        phaseARad = 1.7,
        phaseBRad = 0.3,
        weightA = 0.58,
        weightB = 0.42,
        baseLevel = 0.62,
        swingAmplitude = 0.36,
    ),
    OrganicBarHarmonics(
        freqAHz = 1.19,
        freqBHz = 2.57,
        phaseARad = 3.1,
        phaseBRad = 2.0,
        weightA = 0.60,
        weightB = 0.40,
        baseLevel = 0.58,
        swingAmplitude = 0.40,
    ),
    OrganicBarHarmonics(
        freqAHz = 1.97,
        freqBHz = 3.11,
        phaseARad = 4.4,
        phaseBRad = 1.2,
        weightA = 0.55,
        weightB = 0.45,
        baseLevel = 0.52,
        swingAmplitude = 0.36,
    ),
)

/**
 * Função pura que calcula a altura normalizada (`[EQUALIZER_MIN_FRACTION, EQUALIZER_MAX_FRACTION]`)
 * de cada barra do equalizador orgânico para um instante [elapsedSeconds].
 */
internal fun computeOrganicEqualizerFraction(
    barIndex: Int,
    elapsedSeconds: Double,
    isPlaying: Boolean,
    animate: Boolean,
): Float {
    val safeIndex = barIndex.coerceIn(0, EQUALIZER_BAR_COUNT - 1)
    if (!isPlaying) {
        return EQUALIZER_PAUSED_FRACTIONS[safeIndex]
    }
    if (!animate) {
        return EQUALIZER_ULTRA_LIGHT_PLAYING_FRACTIONS[safeIndex]
    }
    val harmonics = ORGANIC_BAR_HARMONICS[safeIndex]
    val t = elapsedSeconds.coerceAtLeast(0.0)
    val waveA = sin(TWO_PI * harmonics.freqAHz * t + harmonics.phaseARad)
    val waveB = sin(TWO_PI * harmonics.freqBHz * t + harmonics.phaseBRad)
    val combined = harmonics.weightA * waveA + harmonics.weightB * waveB
    val raw = (harmonics.baseLevel + harmonics.swingAmplitude * combined).toFloat()
    return raw.coerceIn(EQUALIZER_MIN_FRACTION, EQUALIZER_MAX_FRACTION)
}

/**
 * Marquee 100% acelerado por GPU (zero recomposições por frame e zero `IntOffset` snapping):
 * - Quando [shouldMarquee] é falso (pausa ou `ultraLight`), usa [TextOverflow.Ellipsis] estático;
 * - Mede a largura natural do texto via `Layout` com `Constraints.Infinity` na horizontal;
 * - Se couber (`textWidthPx <= containerWidthPx`), renderiza estático alinhado à esquerda (zero
 *   animação, zero fade, zero camada offscreen);
 * - Se transbordar (`textWidthPx > containerWidthPx`), desenha duas cópias separadas por `48.dp`
 *   em loop contínuo infinito com `translationX` subpixel (`Float`) e *fading edge* suave de
 *   `14.dp` (`BlendMode.DstIn` sobre `CompositingStrategy.Offscreen`), mantendo a extremidade
 *   inicial 100% nítida durante a pausa coordenada de leitura (~1.5s).
 */
@Composable
internal fun SmoothGpuMarqueeText(
    text: String,
    style: TextStyle,
    color: Color,
    shouldMarquee: Boolean,
    scrollSecondsState: State<Float>,
    modifier: Modifier = Modifier,
) {
    if (!shouldMarquee) {
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier,
        )
        return
    }

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val gapPx = with(density) { MARQUEE_GAP_DP.dp.toPx() }
    val velocityPxPerSec = with(density) { MARQUEE_VELOCITY_DP_PER_SEC.dp.toPx() }
    val fadeEdgePx = with(density) { MARQUEE_FADE_EDGE_DP.dp.toPx() }
    val layoutState = remember { MarqueeLayoutStateHolder() }

    Layout(
        content = {
            Text(
                text = text,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.graphicsLayer {
                    val spec = layoutState.spec
                    if (spec.shouldScroll) {
                        val offsetPx = computeMarqueeOffsetPx(
                            elapsedScrollSeconds = scrollSecondsState.value,
                            velocityPxPerSec = velocityPxPerSec,
                            cycleDistancePx = spec.cycleDistancePx,
                        )
                        translationX = if (isRtl) offsetPx else -offsetPx
                    } else {
                        translationX = 0f
                    }
                },
            )
            Text(
                text = text,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.graphicsLayer {
                    val spec = layoutState.spec
                    if (spec.shouldScroll) {
                        alpha = 1f
                        val offsetPx = computeMarqueeOffsetPx(
                            elapsedScrollSeconds = scrollSecondsState.value,
                            velocityPxPerSec = velocityPxPerSec,
                            cycleDistancePx = spec.cycleDistancePx,
                        )
                        val baseOffset = if (isRtl) -spec.cycleDistancePx else spec.cycleDistancePx
                        translationX = baseOffset + if (isRtl) offsetPx else -offsetPx
                    } else {
                        alpha = 0f
                        translationX = 0f
                    }
                },
            )
        },
        modifier = modifier
            .graphicsLayer {
                val activeScroll = layoutState.spec.shouldScroll
                clip = activeScroll
                compositingStrategy = if (activeScroll) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.Auto
                }
            }
            .drawWithCache {
                val widthPx = size.width
                val heightPx = size.height
                val clampedFadePx = fadeEdgePx.coerceAtMost(widthPx * 0.45f).coerceAtLeast(0f)
                val leftFadeBrush = if (clampedFadePx > 0f) {
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        1f to Color.Black,
                        startX = 0f,
                        endX = clampedFadePx,
                    )
                } else {
                    null
                }
                val rightFadeBrush = if (clampedFadePx > 0f && widthPx > 0f) {
                    Brush.horizontalGradient(
                        0f to Color.Black,
                        1f to Color.Transparent,
                        startX = widthPx - clampedFadePx,
                        endX = widthPx,
                    )
                } else {
                    null
                }
                onDrawWithContent {
                    drawContent()
                    val spec = layoutState.spec
                    if (!spec.shouldScroll || clampedFadePx <= 0f || widthPx <= 0f) {
                        return@onDrawWithContent
                    }
                    val offsetPx = computeMarqueeOffsetPx(
                        elapsedScrollSeconds = scrollSecondsState.value,
                        velocityPxPerSec = velocityPxPerSec,
                        cycleDistancePx = spec.cycleDistancePx,
                    )
                    val leadingFadeProgress = computeMarqueeFadeProgress(offsetPx, clampedFadePx)
                    if (!isRtl) {
                        if (rightFadeBrush != null) {
                            drawRect(
                                brush = rightFadeBrush,
                                topLeft = Offset(widthPx - clampedFadePx, 0f),
                                size = Size(clampedFadePx, heightPx),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                        if (leftFadeBrush != null && leadingFadeProgress > 0.005f) {
                            val shiftX = -clampedFadePx * (1f - leadingFadeProgress)
                            withTransform({ translate(left = shiftX) }) {
                                drawRect(
                                    brush = leftFadeBrush,
                                    topLeft = Offset.Zero,
                                    size = Size(clampedFadePx, heightPx),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        }
                    } else {
                        if (leftFadeBrush != null) {
                            drawRect(
                                brush = leftFadeBrush,
                                topLeft = Offset.Zero,
                                size = Size(clampedFadePx, heightPx),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                        if (rightFadeBrush != null && leadingFadeProgress > 0.005f) {
                            val shiftX = clampedFadePx * (1f - leadingFadeProgress)
                            withTransform({ translate(left = shiftX) }) {
                                drawRect(
                                    brush = rightFadeBrush,
                                    topLeft = Offset(widthPx - clampedFadePx, 0f),
                                    size = Size(clampedFadePx, heightPx),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                        }
                    }
                }
            },
    ) { measurables, constraints ->
        val unboundedConstraints = constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)
        val firstPlaceable = measurables[0].measure(unboundedConstraints)
        val containerWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth.coerceAtLeast(0)
        } else {
            firstPlaceable.width
        }
        val spec = computeMarqueeLoopSpec(
            textWidthPx = firstPlaceable.width,
            containerWidthPx = containerWidth,
            gapPx = gapPx,
        )
        layoutState.spec = spec
        val secondPlaceable = if (spec.shouldScroll) {
            measurables[1].measure(unboundedConstraints)
        } else {
            null
        }
        val layoutWidth = if (spec.shouldScroll) {
            containerWidth
        } else {
            firstPlaceable.width.coerceAtMost(containerWidth)
        }
        layout(layoutWidth, firstPlaceable.height) {
            firstPlaceable.placeRelative(0, 0)
            secondPlaceable?.placeRelative(0, 0)
        }
    }
}

@Composable
private fun IslandEqualizerBars(
    isPlaying: Boolean,
    animate: Boolean,
    onFocusSurface: Boolean = false,
) {
    val mutableBarStates = remember {
        List(EQUALIZER_BAR_COUNT) { index ->
            mutableFloatStateOf(
                computeOrganicEqualizerFraction(
                    barIndex = index,
                    elapsedSeconds = 0.0,
                    isPlaying = isPlaying,
                    animate = animate,
                ),
            )
        }
    }
    // Estados individuais lidos exclusivamente na fase Draw (drawBehind),
    // evitando recomposição por frame quando há média em reprodução (PERF-12).
    val barFractionStates: List<State<Float>> = mutableBarStates

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(isPlaying, animate, lifecycleOwner) {
        if (isPlaying && animate) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var startNanos = 0L
                var lastNanos = 0L
                while (true) {
                    withFrameNanos { frameNanos ->
                        if (startNanos == 0L) {
                            startNanos = frameNanos
                            lastNanos = frameNanos
                        }
                        val elapsedSec = (frameNanos - startNanos) / 1_000_000_000.0
                        val dtSec = ((frameNanos - lastNanos) / 1_000_000_000.0).coerceIn(0.0, 0.1)
                        lastNanos = frameNanos
                        val smoothing = (1.0 - exp(-EQUALIZER_SMOOTH_RATE * dtSec)).toFloat()
                        for (index in mutableBarStates.indices) {
                            val target = computeOrganicEqualizerFraction(
                                barIndex = index,
                                elapsedSeconds = elapsedSec,
                                isPlaying = true,
                                animate = true,
                            )
                            val current = mutableBarStates[index].floatValue
                            mutableBarStates[index].floatValue = (current + (target - current) * smoothing)
                                .coerceIn(EQUALIZER_MIN_FRACTION, EQUALIZER_MAX_FRACTION)
                        }
                    }
                }
            }
        } else if (animate) {
            // Em pausa normal: assenta suavemente até às barras baixas estáticas e termina sem loop ativo.
            val startValues = FloatArray(mutableBarStates.size) { index -> mutableBarStates[index].floatValue }
            val targets = FloatArray(mutableBarStates.size) { index ->
                computeOrganicEqualizerFraction(
                    barIndex = index,
                    elapsedSeconds = 0.0,
                    isPlaying = false,
                    animate = false,
                )
            }
            if (startValues.indices.all { abs(startValues[it] - targets[it]) < 0.001f }) {
                for (index in mutableBarStates.indices) {
                    mutableBarStates[index].floatValue = targets[index]
                }
                return@LaunchedEffect
            }
            var startNanos = 0L
            var finished = false
            while (!finished) {
                withFrameNanos { frameNanos ->
                    if (startNanos == 0L) startNanos = frameNanos
                    val elapsedMs = (frameNanos - startNanos) / 1_000_000L
                    val progress = (elapsedMs.toFloat() / EQUALIZER_SETTLE_DURATION_MS.toFloat()).coerceIn(0f, 1f)
                    val eased = 1f - (1f - progress) * (1f - progress)
                    for (index in mutableBarStates.indices) {
                        mutableBarStates[index].floatValue =
                            startValues[index] + (targets[index] - startValues[index]) * eased
                    }
                    finished = progress >= 1f
                }
            }
        } else {
            // Modo ultraLight: estado estático imediato sem qualquer loop de frame.
            for (index in mutableBarStates.indices) {
                mutableBarStates[index].floatValue = computeOrganicEqualizerFraction(
                    barIndex = index,
                    elapsedSeconds = 0.0,
                    isPlaying = isPlaying,
                    animate = false,
                )
            }
        }
    }

    val scheme = LocalPureGVisualScheme.current
    val monoPalette = LocalGlassPalette.current
    val isLiquidGlass = scheme.profile.isGlass
    val isNothing = scheme.profile.isNothing
    val focusContentColor = scheme.itemFocusedText
    val barColors = remember(
        monoPalette,
        isLiquidGlass,
        isNothing,
        onFocusSurface,
        focusContentColor,
        scheme.onSurface,
        scheme.primary,
        scheme.accent,
    ) {
        when {
            onFocusSurface -> listOf(
                focusContentColor,
                focusContentColor.copy(alpha = 0.86f),
                focusContentColor.copy(alpha = 0.72f),
                focusContentColor.copy(alpha = 0.58f),
            )
            isNothing -> listOf(
                scheme.onSurface,
                scheme.onSurface.copy(alpha = 0.82f),
                scheme.onSurface.copy(alpha = 0.72f),
                scheme.onSurface.copy(alpha = 0.60f),
            )
            isLiquidGlass -> listOf(
                monoPalette.accentPrimary,
                monoPalette.accentPrimary.copy(alpha = 0.82f),
                monoPalette.onGlass.copy(alpha = 0.85f),
                monoPalette.accentPrimary.copy(alpha = 0.68f),
            )
            else -> listOf(
                scheme.primary,
                scheme.accent.copy(alpha = 0.88f),
                scheme.primary.copy(alpha = 0.78f),
                scheme.accent.copy(alpha = 0.66f),
            )
        }
    }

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
                    val fraction = barFractionStates[index].value.coerceIn(
                        EQUALIZER_MIN_FRACTION,
                        EQUALIZER_MAX_FRACTION,
                    )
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
        onFocusSurface -> scheme.itemFocusedText
        else -> scheme.onSurface
    }
    val idleBackgroundColor = idleContentColor.copy(alpha = 0.14f)
    val focusBorderColor = if (onLightFocusSurface) {
        scheme.itemFocusedText.copy(alpha = 0.45f)
    } else {
        scheme.itemFocusedBorder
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
        onFocusSurface -> scheme.itemFocusedText
        else -> scheme.onSurface
    }
    val focusedBorderColor = if (onLightFocusSurface) {
        scheme.itemFocusedText.copy(alpha = 0.45f)
    } else {
        scheme.itemFocusedBorder
    }
    Surface(
        onClick = onClick,
        modifier = modifier.height(32.dp),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = idleContentColor.copy(alpha = 0.14f),
            contentColor = idleContentColor,
            focusedContainerColor = if (isMonoGlass) monoPalette.focusPill else scheme.primary,
            focusedContentColor = if (isMonoGlass) monoPalette.onFocusPill else scheme.onPrimary,
            pressedContainerColor = if (isMonoGlass) monoPalette.focusPill else scheme.primary,
            pressedContentColor = if (isMonoGlass) monoPalette.onFocusPill else scheme.onPrimary,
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
