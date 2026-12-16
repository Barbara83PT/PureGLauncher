package io.pureg.launcher.ui.themes.material

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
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
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGVisualScheme

/**
 * Lote 1 — Home Material exclusiva (LauncherX): prateleira de favoritas com cartões
 * tonais largos alinhados à esquerda + botão Gerir no fim. Só é usada quando o tema
 * ativo é PureG Material; Glass e Nothing mantêm o seu próprio layout.
 */
@Composable
fun MaterialHomeFavoritesShelf(
    hasDynamicScene: Boolean,
    favoriteApps: List<InstalledApp>,
    iconMetrics: AppIconMetrics,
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
    hasTopRightCard: Boolean = false,
) {
    val scheme = LocalPureGVisualScheme.current
    val layoutDirection = LocalLayoutDirection.current
    val isNight = !scheme.isDay
    val headingColor = if (hasDynamicScene || isNight) scheme.wallpaperText else scheme.onSurface
    val subColor = if (hasDynamicScene || isNight) scheme.wallpaperTextMuted else scheme.onSurfaceVariant
    val textShadow = if (hasDynamicScene || isNight) scheme.wallpaperTextShadow else null

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    style = MaterialTheme.typography.bodyMedium.copy(shadow = textShadow),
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
        } else if (favoriteApps.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.home_favorites_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        shadow = textShadow,
                    ),
                    color = headingColor,
                    maxLines = 1,
                    overflow = TextOverflow.Visible,
                )
                Text(
                    text = stringResource(R.string.home_favorites_zen_hint),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 14.sp,
                        shadow = textShadow,
                    ),
                    color = subColor,
                    maxLines = 1,
                    overflow = TextOverflow.Visible,
                )
            }
        }

        if (favoriteApps.isEmpty()) {
            val emptyUp = if (hasTopRightCard && topRightCardFocusRequester != null) {
                topRightCardFocusRequester
            } else {
                topBarFocusRequester
            }
            FavoritesEmptyState(
                onBrowseApps = onBrowseApps,
                firstFocusRequester = firstFavoriteFocusRequester,
                upFocusRequester = emptyUp,
            )
        } else {
            LazyRow(
                state = favoritesRowState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp),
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
                        (index >= 1 || favoriteApps.size == 1)
                    ) {
                        topRightCardFocusRequester
                    } else {
                        topBarFocusRequester
                    }
                    val focusModifier = Modifier
                        .then(
                            if (index == firstVisibleFavoriteIndex && firstFavoriteFocusRequester != null) {
                                Modifier.focusRequester(firstFavoriteFocusRequester)
                            } else {
                                Modifier
                            },
                        )
                        .focusProperties {
                            if (upTarget != null) up = upTarget
                            if (index == 0) {
                                applyHorizontalFocus(layoutDirection = layoutDirection, start = FocusRequester.Cancel)
                            }
                            down = FocusRequester.Cancel
                        }
                    MaterialFavoriteCard(
                        app = app,
                        metrics = iconMetrics,
                        isBeingMoved = moveMode?.packageName == app.packageName,
                        onClick = {
                            if (moveMode?.packageName == app.packageName) onFinishMoveMode() else onLaunchApp(app)
                        },
                        onLongClick = { onOpenAppMenu(app) },
                        onMoveDelta = onMoveFavoriteDelta,
                        onFinishMove = onFinishMoveMode,
                        modifier = focusModifier,
                    )
                }

                if (moveMode == null) {
                    item(key = "home_manage_favorites") {
                        val upTarget = if (hasTopRightCard && topRightCardFocusRequester != null) {
                            topRightCardFocusRequester
                        } else {
                            topBarFocusRequester
                        }
                        MaterialManageFavoritesCard(
                            onClick = onBrowseApps,
                            modifier = Modifier.focusProperties {
                                if (upTarget != null) up = upTarget
                                down = FocusRequester.Cancel
                                applyHorizontalFocus(layoutDirection = layoutDirection, end = FocusRequester.Cancel)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialFavoriteCard(
    app: InstalledApp,
    metrics: AppIconMetrics,
    isBeingMoved: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMoveDelta: (Int) -> Unit,
    onFinishMove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val profile = LocalPerformanceProfile.current
    val keyHandler = remember(app.packageName) { AppTileDpadKeyHandler() }
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val cardBg = when {
        isBeingMoved -> scheme.itemSelectedBg
        else -> scheme.surfaceContainerHigh.copy(alpha = if (scheme.isDay) 0.94f else 0.90f)
    }
    val focusedBg = scheme.itemFocusedBg
    val content = scheme.onSurface
    val focusedContent = scheme.itemFocusedText
    val iconBg = when {
        isFocused -> focusedContent.copy(alpha = 0.14f)
        isBeingMoved -> scheme.itemSelectedText.copy(alpha = 0.14f)
        else -> scheme.surfaceContainerLow
    }
    val iconTintBgContainer = iconBg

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
            .width(208.dp)
            .height(84.dp)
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
            containerColor = cardBg,
            contentColor = content,
            focusedContainerColor = focusedBg,
            focusedContentColor = focusedContent,
            pressedContainerColor = focusedBg,
            pressedContentColor = focusedContent,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (isBeingMoved) {
                Border(BorderStroke(scheme.focusBorderWidth, scheme.success), shape = cardShape)
            } else {
                Border.None
            },
            focusedBorder = Border(
                BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = cardShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(iconTintBgContainer, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = iconRequest,
                    contentDescription = app.label,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.size(34.dp),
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
                    color = if (isFocused || isBeingMoved) focusedContent else content,
                    maxLines = 1,
                    overflow = TextOverflow.Visible,
                )
                Text(
                    text = stringResource(app.functionalCategory.labelRes),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                    ),
                    color = if (isFocused) focusedContent.copy(alpha = 0.82f) else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Visible,
                )
            }
        }
    }
}

@Composable
private fun MaterialManageFavoritesCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val shape = RoundedCornerShape(scheme.cardRadius)
    val label = stringResource(R.string.home_favorites_manage_short)
    Surface(
        onClick = onClick,
        modifier = modifier
            .semantics { testTag = "home_manage_favorites" }
            .width(112.dp)
            .height(84.dp),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.surfaceContainerLow.copy(alpha = 0.90f),
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = shape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "+ $label",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = scheme.labelFont,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Visible,
            )
        }
    }
}
