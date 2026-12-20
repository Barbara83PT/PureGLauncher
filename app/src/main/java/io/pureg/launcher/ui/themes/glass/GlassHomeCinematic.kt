package io.pureg.launcher.ui.themes.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.AppIconMetrics
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.AppMoveModeState
import io.pureg.launcher.ui.components.AppTileDpadKeyHandler
import io.pureg.launcher.ui.components.AppTileKeyAction
import io.pureg.launcher.ui.components.FavoritesEmptyState
import io.pureg.launcher.ui.components.PureGAppIconCard
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Lote 1 — Cabeçalho cinematográfico exclusivo do tema `PureG Glass` (Stitch
 * `pureg_glass_in_cio`): relógio tipográfico `48.sp` flutuante com a pílula de
 * meteorologia de vidro por baixo, sobre o wallpaper vivo. O texto sobre
 * wallpaper mantém o emparelhamento de tinta do tema (antracite + halo em Dia).
 */
@Composable
fun GlassHomeClockBlock(
    timeText: String,
    dateLine: String,
    weatherCompact: String,
    inkColor: Color,
    textShadow: Shadow?,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(scheme.cardRadius)
    val focusedClockBg = if (inkColor == Color.White) {
        Color.Black.copy(alpha = 0.42f)
    } else {
        scheme.hudSurfaceFocused.copy(alpha = 0.55f)
    }
    val pressedClockBg = if (inkColor == Color.White) {
        Color.Black.copy(alpha = 0.52f)
    } else {
        scheme.hudSurfaceFocused.copy(alpha = 0.65f)
    }

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = inkColor,
            focusedContainerColor = focusedClockBg,
            focusedContentColor = inkColor,
            pressedContainerColor = pressedClockBg,
            pressedContentColor = inkColor,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displaySmall.copy(
                    fontFamily = scheme.displayFont,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 48.sp,
                    lineHeight = 52.sp,
                    letterSpacing = (-1).sp,
                    shadow = textShadow,
                ),
                color = inkColor,
            )
            if (dateLine.isNotBlank()) {
                Text(
                    text = dateLine,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        shadow = textShadow,
                    ),
                    color = inkColor.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.glassTvOsSurface(
                    tokens = tokens,
                    cornerRadius = 999.dp,
                    ultraLight = ultraLight,
                    baseColor = tokens.pillBg,
                ).padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_weather),
                    contentDescription = null,
                    tint = if (scheme.isDay) scheme.primary else Color(0xFFFFD60A),
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = weatherCompact,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = tokens.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Lote 1 — Dock de favoritas de vidro CENTRADA e suspensa (`pureg_glass_in_cio`):
 * painel flutuante `max-w 1040.dp` com cabeçalho (`Aplicações Favoritas` + pista
 * de comando remoto) e fila horizontal de cartões panorâmicos `112.dp` terminada
 * em `+ Gerir`. Toda a navegação D-Pad, modo Mover, scroll e restauração de foco
 * da `HomeScreen` são preservados (mesmos `FocusRequester`, chaves e teclas).
 */
@Composable
fun GlassHomeDock(
    favoriteApps: List<InstalledApp>,
    iconMetrics: AppIconMetrics,
    showLabels: Boolean = true,
    moveMode: AppMoveModeState?,
    favoritesRowState: LazyListState,
    firstVisibleFavoriteIndex: Int,
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenAppMenu: (InstalledApp) -> Unit,
    onMoveFavoriteDelta: (Int) -> Unit,
    onFinishMoveMode: () -> Unit,
    onBrowseApps: () -> Unit,
    modifier: Modifier = Modifier,
    topBarFocusRequester: FocusRequester? = null,
    firstFavoriteFocusRequester: FocusRequester? = null,
    topRightCardFocusRequester: FocusRequester? = null,
    weatherFocusRequester: FocusRequester? = null,
    hasTopRightCard: Boolean = false,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current
    val layoutDirection = LocalLayoutDirection.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (moveMode != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.apps_move_mode_banner, moveMode.label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.success,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                PureGFilterChip(
                    label = stringResource(R.string.apps_move_mode_done),
                    selected = true,
                    onClick = onFinishMoveMode,
                )
            }
        }

        if (favoriteApps.isEmpty()) {
            FavoritesEmptyState(
                onBrowseApps = onBrowseApps,
                firstFocusRequester = firstFavoriteFocusRequester,
                upFocusRequester = weatherFocusRequester ?: topBarFocusRequester,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                GlassTvOsPanel(
                    tokens = tokens,
                    ultraLight = ultraLight,
                    modifier = Modifier
                        .widthIn(max = GlassTvOsDimensions.dockMaxWidth)
                        .semantics { testTag = "home_favorites_shelf" },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {

                        LazyRow(
                            state = favoritesRowState,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            itemsIndexed(
                                items = favoriteApps,
                                key = { _, app -> app.packageName },
                            ) { index, app ->
                                val upTarget = if (
                                    hasTopRightCard &&
                                    topRightCardFocusRequester != null &&
                                    index >= 2
                                ) {
                                    topRightCardFocusRequester
                                } else {
                                    weatherFocusRequester ?: topBarFocusRequester
                                }
                                PureGAppIconCard(
                                    app = app,
                                    metrics = iconMetrics,
                                    indexInContainer = index,
                                    isBeingMoved = moveMode?.packageName == app.packageName,
                                    onClick = { if (moveMode?.packageName == app.packageName) onFinishMoveMode() else onLaunchApp(app) },
                                    onLongClick = { if (!isBeingMovedCard(moveMode, app)) onOpenAppMenu(app) },
                                    onMoveDelta = onMoveFavoriteDelta,
                                    onFinishMove = onFinishMoveMode,
                                    showLabel = showLabels,
                                    labelColorOverride = tokens.text,
                                    focusedLabelColorOverride = tokens.focusText,
                                    surfaceModifier = Modifier
                                        .then(
                                            if (index == firstVisibleFavoriteIndex && firstFavoriteFocusRequester != null) {
                                                Modifier.focusRequester(firstFavoriteFocusRequester)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .focusProperties {
                                            if (upTarget != null) {
                                                up = upTarget
                                            }
                                            if (index == 0) {
                                                applyHorizontalFocus(
                                                    layoutDirection = layoutDirection,
                                                    start = FocusRequester.Cancel,
                                                )
                                            }
                                            down = FocusRequester.Cancel
                                        },
                                )
                            }

                            if (moveMode == null) {
                                item(key = "home_manage_favorites") {
                                    val manageUpTarget = if (
                                        hasTopRightCard &&
                                        topRightCardFocusRequester != null
                                    ) {
                                        topRightCardFocusRequester
                                    } else {
                                        topBarFocusRequester
                                    }
                                    GlassHomeDockManageCard(
                                        tokens = tokens,
                                        ultraLight = ultraLight,
                                        onClick = onBrowseApps,
                                        modifier = Modifier.focusProperties {
                                            if (manageUpTarget != null) {
                                                up = manageUpTarget
                                            }
                                            down = FocusRequester.Cancel
                                            applyHorizontalFocus(
                                                layoutDirection = layoutDirection,
                                                end = FocusRequester.Cancel,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun isBeingMovedCard(moveMode: AppMoveModeState?, app: InstalledApp): Boolean =
    moveMode?.packageName == app.packageName

/**
 * Cartão panorâmico do dock Glass (`112.dp`, ícone `56.dp` + nome + categoria),
 * com *White Focus Pill* tvOS no foco e suporte completo ao Modo Mover
 * (`AppTileDpadKeyHandler` partilhado com os restantes temas).
 */
@Composable
private fun GlassHomeDockCard(
    app: InstalledApp,
    metrics: AppIconMetrics,
    isBeingMoved: Boolean,
    tokens: GlassTvOsTokens,
    ultraLight: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoveDelta: (Int) -> Unit,
    onFinishMove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val profile = LocalPerformanceProfile.current
    val keyHandler = remember(app.packageName) { AppTileDpadKeyHandler() }
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(GlassTvOsDimensions.cardRadius)
    val focused = isFocused

    val iconRequest = remember(
        app.packageName,
        app.activityName,
        metrics.targetWidthPx,
        metrics.targetHeightPx,
        profile.ultraLightActive,
        profile.preferRgb565,
    ) {
        val (targetW, targetH) = metrics.resolvePixelTargets(
            preferBanner = false,
            ultraLightActive = profile.ultraLightActive,
        )
        AppIconRequest(
            packageName = app.packageName,
            activityName = app.activityName,
            preferBanner = false,
            targetWidthPx = targetW,
            targetHeightPx = targetH,
            preferRgb565 = profile.preferRgb565,
            padNonAdaptiveIcon = true,
        )
    }

    Surface(
        onClick = { if (isBeingMoved) onFinishMove() else onClick() },
        onLongClick = { if (!isBeingMoved) onLongClick() },
        modifier = modifier
            .width(224.dp)
            .height(GlassTvOsDimensions.dockCardHeight)
            .onFocusChanged { state ->
                isFocused = state.isFocused
                if (!state.isFocused) keyHandler.resetOnFocusLost()
            }
            .onPreviewKeyEvent { keyEvent ->
                val outcome = keyHandler.onPreviewKeyEvent(
                    event = keyEvent,
                    isBeingMoved = isBeingMoved,
                    gridColumns = 1,
                )
                when (val action = outcome.action) {
                    AppTileKeyAction.Click -> if (isBeingMoved) onFinishMove() else onClick()
                    AppTileKeyAction.FinishMove -> onFinishMove()
                    AppTileKeyAction.LongClick -> onLongClick()
                    is AppTileKeyAction.MoveDelta -> onMoveDelta(action.delta)
                    null -> Unit
                }
                outcome.consumed
            },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isBeingMoved) scheme.itemSelectedBg else tokens.cardRest,
            contentColor = tokens.text,
            focusedContainerColor = tokens.focusBg,
            focusedContentColor = tokens.focusText,
            pressedContainerColor = tokens.focusBg,
            pressedContentColor = tokens.focusText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (isBeingMoved) {
                Border(BorderStroke(scheme.focusBorderWidth, scheme.success), shape = cardShape)
            } else {
                Border(BorderStroke(1.dp, tokens.border), shape = cardShape)
            },
            focusedBorder = Border.None,
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = if (ultraLight || !profile.enableHeavyShadowsAndGlow) {
                Glow.None
            } else {
                Glow(elevationColor = Color.Black.copy(alpha = 0.50f), elevation = 20.dp)
            },
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_CARD,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(
                        color = if (focused) tokens.focusText.copy(alpha = 0.10f) else scheme.accent.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(14.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = iconRequest,
                    contentDescription = app.label,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.size(38.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                    ),
                    color = if (focused) tokens.focusText else tokens.text,
                    maxLines = 1,
                    overflow = TextOverflow.Visible,
                )
                Text(
                    text = stringResource(app.functionalCategory.labelRes),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                    ),
                    color = if (focused) tokens.focusSubtext else tokens.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Visible,
                )
            }
        }
    }
}

/**
 * Cartão `+ Gerir` do fim do dock Glass (preserva `testTag home_manage_favorites`).
 */
@Composable
private fun GlassHomeDockManageCard(
    tokens: GlassTvOsTokens,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember { mutableStateOf(false) }
    val label = stringResource(R.string.home_favorites_manage_short)
    val cardShape = RoundedCornerShape(GlassTvOsDimensions.cardRadius)

    Surface(
        onClick = onClick,
        modifier = modifier
            .semantics { testTag = "home_manage_favorites" }
            .width(116.dp)
            .height(GlassTvOsDimensions.dockCardHeight)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = tokens.cardRest,
            contentColor = tokens.text,
            focusedContainerColor = tokens.focusBg,
            focusedContentColor = tokens.focusText,
            pressedContainerColor = tokens.focusBg,
            pressedContentColor = tokens.focusText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, tokens.border), shape = cardShape),
            focusedBorder = Border.None,
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = if (ultraLight || !LocalPerformanceProfile.current.enableHeavyShadowsAndGlow) {
                Glow.None
            } else {
                Glow(elevationColor = Color.Black.copy(alpha = 0.50f), elevation = 20.dp)
            },
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_CARD,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().fillMaxHeight().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = if (isFocused) tokens.focusText else scheme.accent,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label.removePrefix("+ "),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = scheme.headlineFont,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = if (isFocused) tokens.focusText else tokens.text,
                maxLines = 1,
                overflow = TextOverflow.Visible,
            )
        }
    }
}
