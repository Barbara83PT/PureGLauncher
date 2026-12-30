package io.pureg.launcher.ui.themes.material

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalDensity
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
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.ui.DynamicWallpaperUiState
import io.pureg.launcher.ui.AppMoveModeState
import io.pureg.launcher.ui.components.AppTileDpadKeyHandler
import io.pureg.launcher.ui.components.AppTileKeyAction
import io.pureg.launcher.ui.components.FavoritesEmptyState
import io.pureg.launcher.ui.components.PureGAppIconCard
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.horizontalFadingEdges
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGVisualScheme

/**
 * Resolve o estilo das etiquetas das apps no tema Material para evitar «autocolantes»
 * brancos sobre fundos escuros (Wallpaper Dinâmico ou foto personalizada escura).
 * Reserva a pílula clara translúcida para fundos estáticos claros (ou fotos muito claras)
 * no Modo Dia onde texto branco perderia contraste.
 */
data class MaterialAppLabelStyle(
    val useLightPill: Boolean,
    val labelColorOverride: Color?,
    val labelBackdropColor: Color?,
    val labelBackdropBorderColor: Color?,
)

fun resolveMaterialAppLabelStyle(
    isDay: Boolean,
    hasDynamicScene: Boolean,
    schemeOnSurface: Color,
    dynamicWallpaper: DynamicWallpaperUiState? = null,
): MaterialAppLabelStyle {
    if (!isDay) {
        return MaterialAppLabelStyle(
            useLightPill = false,
            labelColorOverride = null,
            labelBackdropColor = null,
            labelBackdropBorderColor = null,
        )
    }
    if (hasDynamicScene) {
        val isBrightCustomPhoto = dynamicWallpaper != null &&
            dynamicWallpaper.sourceMode == WallpaperSourceMode.CUSTOM_PHOTO &&
            !(dynamicWallpaper.customPhotoNightDimming && dynamicWallpaper.scene?.period == DayPeriod.NIGHT) &&
            dynamicWallpaper.customPhotoBottomLuma >= 0.62f &&
            ((dynamicWallpaper.customPhotoTopLuma + dynamicWallpaper.customPhotoBottomLuma) * 0.5f) >= 0.58f
        if (!isBrightCustomPhoto) {
            return MaterialAppLabelStyle(
                useLightPill = false,
                labelColorOverride = null,
                labelBackdropColor = null,
                labelBackdropBorderColor = null,
            )
        }
    }
    return MaterialAppLabelStyle(
        useLightPill = true,
        labelColorOverride = schemeOnSurface,
        labelBackdropColor = Color.White.copy(alpha = 0.62f),
        labelBackdropBorderColor = Color.Black.copy(alpha = 0.06f),
    )
}

/**
 * Lote 1 — Home Material exclusiva (LauncherX): prateleira de favoritas com cartões
 * tonais largos alinhados à esquerda + botão Gerir no fim. Só é usada quando o tema
 * ativo é PureG Material; Glass e Nothing mantêm o seu próprio layout.
 */
@Composable
fun MaterialHomeFavoritesShelf(
    hasDynamicScene: Boolean,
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
    dynamicWallpaper: DynamicWallpaperUiState? = null,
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
                    .padding(horizontal = 48.dp)
                    .background(scheme.sheetSurface, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.apps_move_mode_banner, moveMode.label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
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
                28.dp

        if (!isFavoritesLoaded) {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dockPlaceholderHeight),
            )
        } else if (favoriteApps.isEmpty()) {
            val emptyUp = weatherFocusRequester ?: if (hasTopRightCard && topRightCardFocusRequester != null) {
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
            val ultraLight = LocalPerformanceProfile.current.ultraLightActive
            LazyRow(
                state = favoritesRowState,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalFadingEdges(startWidth = 22.dp, endWidth = 22.dp, enabled = !ultraLight),
                contentPadding = PaddingValues(horizontal = 48.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top,
            ) {
                itemsIndexed(
                    items = favoriteApps,
                    key = { _, app -> app.packageName },
                    contentType = { _, _ -> "material_favorite_app" },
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
                    val focusModifier = Modifier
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
                            if (upTarget != null) up = upTarget
                            if (index == 0) {
                                applyHorizontalFocus(layoutDirection = layoutDirection, start = FocusRequester.Cancel)
                            }
                            down = FocusRequester.Cancel
                        }
                    val labelStyle = resolveMaterialAppLabelStyle(
                        isDay = scheme.isDay,
                        hasDynamicScene = hasDynamicScene,
                        schemeOnSurface = scheme.onSurface,
                        dynamicWallpaper = dynamicWallpaper,
                    )
                    PureGAppIconCard(
                        app = app,
                        metrics = iconMetrics,
                        indexInContainer = index,
                        isBeingMoved = moveMode?.packageName == app.packageName,
                        onClick = {
                            if (moveMode?.packageName == app.packageName) onFinishMoveMode() else onLaunchApp(app)
                        },
                        onLongClick = { onOpenAppMenu(app) },
                        onMoveDelta = onMoveFavoriteDelta,
                        onFinishMove = onFinishMoveMode,
                        showLabel = showLabels,
                        labelColorOverride = labelStyle.labelColorOverride,
                        focusedLabelColorOverride = labelStyle.labelColorOverride,
                        labelBackdropColor = labelStyle.labelBackdropColor,
                        labelBackdropBorderColor = labelStyle.labelBackdropBorderColor,
                        surfaceModifier = focusModifier,
                    )
                }

                if (moveMode == null) {
                    item(key = "home_manage_favorites", contentType = "material_manage_favorites") {
                        val upTarget = if (hasTopRightCard && topRightCardFocusRequester != null) {
                            topRightCardFocusRequester
                        } else {
                            weatherFocusRequester ?: topBarFocusRequester
                        }
                        val manageLabelStyle = resolveMaterialAppLabelStyle(
                            isDay = scheme.isDay,
                            hasDynamicScene = hasDynamicScene,
                            schemeOnSurface = scheme.onSurface,
                            dynamicWallpaper = dynamicWallpaper,
                        )
                        MaterialManageFavoritesCard(
                            iconMetrics = iconMetrics,
                            showLabels = showLabels,
                            onClick = onBrowseApps,
                            useDarkTonalOverBackdrop = hasDynamicScene && !manageLabelStyle.useLightPill,
                            modifier = Modifier
                                .then(
                                    if (manageFavoritesFocusRequester != null) {
                                        Modifier.focusRequester(manageFavoritesFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                )
                                .focusProperties {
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
    iconMetrics: AppIconMetrics,
    showLabels: Boolean,
    onClick: () -> Unit,
    useDarkTonalOverBackdrop: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val shape = iconMetrics.shape.composeShape()
    val label = stringResource(R.string.home_favorites_manage_short)
    val containerColor = when {
        !scheme.isDay -> scheme.surfaceContainerLow.copy(alpha = 0.90f)
        useDarkTonalOverBackdrop -> Color(0xFF1E1F20).copy(alpha = 0.42f)
        else -> scheme.surfaceContainerHigh.copy(alpha = 0.56f)
    }
    val contentColor = when {
        !scheme.isDay -> scheme.onSurface
        useDarkTonalOverBackdrop -> Color.White
        else -> scheme.onSurface
    }
    val labelReserve = with(LocalDensity.current) {
        MaterialTheme.typography.bodyMedium.lineHeight.toDp()
    }
    val restingBorder = when {
        !scheme.isDay -> Border.None
        useDarkTonalOverBackdrop -> Border(
            BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
            shape = shape,
        )
        else -> Border(
            BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f)),
            shape = shape,
        )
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
                .aspectRatio(iconMetrics.shape.aspectRatio),
            shape = ClickableSurfaceDefaults.shape(shape = shape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = containerColor,
                contentColor = contentColor,
                focusedContainerColor = scheme.itemFocusedBg,
                focusedContentColor = scheme.itemFocusedText,
                pressedContainerColor = scheme.itemFocusedBg,
                pressedContentColor = scheme.itemFocusedText,
            ),
            border = ClickableSurfaceDefaults.border(
                border = restingBorder,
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
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = label.removePrefix("+ "),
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
        if (showLabels) {
            Spacer(modifier = Modifier.height(labelReserve))
        }
    }
}
