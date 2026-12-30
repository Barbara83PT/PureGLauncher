package io.pureg.launcher.ui.themes.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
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
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.wallpaper.WeatherCondition
import io.pureg.launcher.feature.apps.AppIconMetrics
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.weather.MoonWeatherInfo
import io.pureg.launcher.ui.AppMoveModeState
import io.pureg.launcher.ui.components.FavoritesEmptyState
import io.pureg.launcher.ui.components.MoonPhaseIcon
import io.pureg.launcher.ui.components.PureGAppIconCard
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.WeatherConditionIcon
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.horizontalFadingEdges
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
    weatherCondition: WeatherCondition = WeatherCondition.CLEAR,
    weatherIsNight: Boolean = false,
    moonInfo: MoonWeatherInfo? = null,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(scheme.cardRadius)
    val isLightInk = inkColor.luminance() > 0.5f
    val focusedClockBg = if (isLightInk) {
        scheme.scrim.copy(alpha = 0.42f)
    } else {
        scheme.hudSurfaceFocused.copy(alpha = 0.55f)
    }
    val pressedClockBg = if (isLightInk) {
        scheme.scrim.copy(alpha = 0.52f)
    } else {
        scheme.hudSurfaceFocused.copy(alpha = 0.65f)
    }

    // Glass (ideia2 · Cinema Horizontal): metade superior do céu 100% livre para Sol/Lua;
    // relógio 58.sp Wix Madefor, data, tempo e Lua numa linha horizontal limpa logo acima da doca.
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
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine),
    ) {
        val useDayClockPlate = scheme.isDay
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = if (useDayClockPlate) {
                    Modifier
                        .glassTvOsSurface(
                            tokens = tokens,
                            cornerRadius = 999.dp,
                            ultraLight = ultraLight,
                            baseColor = tokens.pillBg,
                        )
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                } else {
                    Modifier
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = scheme.displayFont,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium,
                        fontSize = 58.sp,
                        lineHeight = 60.sp,
                        letterSpacing = (-1.2).sp,
                        shadow = if (useDayClockPlate) null else textShadow,
                    ),
                    color = if (useDayClockPlate) tokens.text else inkColor,
                    maxLines = 1,
                    softWrap = false,
                )
                if (dateLine.isNotBlank()) {
                    Text(
                        text = dateLine,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            shadow = if (useDayClockPlate) null else textShadow,
                        ),
                        color = if (useDayClockPlate) tokens.textMuted else inkColor.copy(alpha = 0.88f),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .glassTvOsSurface(
                        tokens = tokens,
                        cornerRadius = 999.dp,
                        ultraLight = ultraLight,
                        baseColor = tokens.pillBg,
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WeatherConditionIcon(
                    condition = weatherCondition,
                    isNight = weatherIsNight,
                    tint = if (scheme.isDay) scheme.primary else scheme.tertiary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = weatherCompact,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = tokens.text,
                    maxLines = 1,
                    softWrap = false,
                )
                if (moonInfo != null) {
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 14.sp,
                        ),
                        color = tokens.textMuted,
                        maxLines = 1,
                    )
                    MoonPhaseIcon(
                        phase = moonInfo.phase,
                        tint = if (scheme.isDay) scheme.primary else scheme.tertiary,
                        isObscuredByClouds = moonInfo.isObscuredByClouds,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "${stringResource(moonInfo.phase.labelRes)} ${moonInfo.illuminationPercent}%",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                        color = tokens.textMuted,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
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
    isFavoritesLoaded: Boolean = true,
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
    restoreFavoriteFocusRequester: FocusRequester? = null,
    restoreFavoritePackage: String? = null,
    manageFavoritesFocusRequester: FocusRequester? = null,
    onFavoriteFocused: (String) -> Unit = {},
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
                    .padding(horizontal = 48.dp)
                    .glassTvOsSurface(
                        tokens = tokens,
                        cornerRadius = 16.dp,
                        ultraLight = ultraLight,
                        baseColor = tokens.pillBg,
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.apps_move_mode_banner, moveMode.label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                PureGFilterChip(
                    label = stringResource(R.string.apps_move_mode_done),
                    selected = true,
                    onClick = onFinishMoveMode,
                )
            }
        }

        val dockPlaceholderHeight =
            (iconMetrics.rowCardWidth / iconMetrics.shape.aspectRatio) +
                (if (showLabels) 26.dp else 0.dp) +
                48.dp

        if (!isFavoritesLoaded) {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dockPlaceholderHeight),
            )
        } else if (favoriteApps.isEmpty()) {
            FavoritesEmptyState(
                onBrowseApps = onBrowseApps,
                firstFocusRequester = firstFavoriteFocusRequester,
                upFocusRequester = weatherFocusRequester ?: topBarFocusRequester,
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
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
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {

                        LazyRow(
                            state = favoritesRowState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalFadingEdges(startWidth = 14.dp, endWidth = 14.dp, enabled = !ultraLight),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            itemsIndexed(
                                items = favoriteApps,
                                key = { _, app -> app.packageName },
                                contentType = { _, _ -> "glass_favorite_app" },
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
                                    focusedLabelColorOverride = tokens.text,
                                    surfaceModifier = Modifier
                                        .then(
                                            if (index == firstVisibleFavoriteIndex && firstFavoriteFocusRequester != null) {
                                                Modifier.focusRequester(firstFavoriteFocusRequester)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .then(
                                            if (restoreFavoriteFocusRequester != null && app.packageName == restoreFavoritePackage) {
                                                Modifier.focusRequester(restoreFavoriteFocusRequester)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .onFocusChanged { if (it.isFocused) onFavoriteFocused(app.packageName) }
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
                                    val manageUpTarget = GlassHomeDockFocusPolicy.resolveManageUpTarget(
                                        hasTopRightCard = hasTopRightCard,
                                        topRightCardTarget = topRightCardFocusRequester,
                                        weatherTarget = weatherFocusRequester,
                                        topBarTarget = topBarFocusRequester,
                                    )
                                    GlassHomeDockManageCard(
                                        tokens = tokens,
                                        ultraLight = ultraLight,
                                        iconMetrics = iconMetrics,
                                        showLabels = showLabels,
                                        onClick = onBrowseApps,
                                        modifier = Modifier
                                            .then(
                                                if (manageFavoritesFocusRequester != null) {
                                                    Modifier.focusRequester(manageFavoritesFocusRequester)
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .focusProperties {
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
 * Política pura (testável em JVM) de foco D-Pad `UP` no cartão `+ Gerir` do dock Glass:
 * mantém consistência com os ícones do dock e não salta por cima do bloco Relógio/Meteorologia
 * quando este está focável.
 */
internal object GlassHomeDockFocusPolicy {
    fun <T> resolveManageUpTarget(
        hasTopRightCard: Boolean,
        topRightCardTarget: T?,
        weatherTarget: T?,
        topBarTarget: T?,
    ): T? = if (hasTopRightCard && topRightCardTarget != null) {
        topRightCardTarget
    } else {
        weatherTarget ?: topBarTarget
    }
}

/**
 * Cartão `+ Gerir` do fim do dock Glass (preserva `testTag home_manage_favorites`).
 */
@Composable
private fun GlassHomeDockManageCard(
    tokens: GlassTvOsTokens,
    ultraLight: Boolean,
    iconMetrics: AppIconMetrics,
    showLabels: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember { mutableStateOf(false) }
    val label = stringResource(R.string.home_favorites_manage_short)
    val cardShape = iconMetrics.shape.composeShape()
    val labelReserve = with(LocalDensity.current) {
        MaterialTheme.typography.bodyMedium.lineHeight.toDp()
    }

    Column(
        modifier = Modifier.width(iconMetrics.rowCardWidth),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            onClick = onClick,
            modifier = modifier
                .semantics { testTag = "home_manage_favorites" }
                .fillMaxWidth()
                .aspectRatio(iconMetrics.shape.aspectRatio)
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
                focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = cardShape),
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
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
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
        if (showLabels) {
            Spacer(modifier = Modifier.height(labelReserve))
        }
    }
}
