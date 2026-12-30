package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.AdaptiveAccentCache
import io.pureg.launcher.feature.apps.AppIconMetrics
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.theme.LocalDominantIconAccentEnabled
import io.pureg.launcher.ui.theme.LocalGlassPalette
import io.pureg.launcher.ui.theme.LocalNothingPalette
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.TvFocusDefaults
import kotlinx.coroutines.launch

/**
 * Cartão reutilizável único para qualquer aplicação (Favoritos, Grelha de Aplicações e Streaming),
 * adaptando proporção (16:9, Quadrado, Redondo), tamanho, centragem do ícone e foco D-Pad sem distorção.
 */
@Composable
fun PureGAppIconCard(
    app: InstalledApp,
    metrics: AppIconMetrics,
    indexInContainer: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    isBeingMoved: Boolean = false,
    gridColumns: Int = 1,
    onMoveDelta: (Int) -> Unit = {},
    onFinishMove: () -> Unit = {},
    showFavoriteBadge: Boolean = false,
    showLabel: Boolean = true,
    fillAvailableWidth: Boolean = false,
    labelColorOverride: Color? = null,
    focusedLabelColorOverride: Color? = null,
    labelBackdropColor: Color? = null,
    labelBackdropBorderColor: Color? = null,
    surfaceModifier: Modifier = Modifier,
) {
    val performanceProfile = LocalPerformanceProfile.current
    val focusRequester = remember(app.packageName) { FocusRequester() }
    val interactionSource = remember(app.packageName) { MutableInteractionSource() }
    val keyHandler = remember(app.packageName) { AppTileDpadKeyHandler() }
    val activePress = remember(app.packageName) { mutableStateOf<PressInteraction.Press?>(null) }
    val coroutineScope = rememberCoroutineScope()
    var isFocused by remember { mutableStateOf(false) }
    var appAccents by remember(app.packageName) {
        mutableStateOf(AdaptiveAccentCache.get(app.packageName))
    }

    fun dispatchPressEffect(effect: DpadPressEffect?) {
        when (effect) {
            DpadPressEffect.StartPress -> {
                val previous = activePress.value
                val next = PressInteraction.Press(Offset.Zero)
                activePress.value = next
                coroutineScope.launch {
                    if (previous != null) {
                        interactionSource.emit(PressInteraction.Cancel(previous))
                    }
                    interactionSource.emit(next)
                }
            }

            DpadPressEffect.ReleasePress -> {
                val current = activePress.value ?: return
                activePress.value = null
                coroutineScope.launch {
                    interactionSource.emit(PressInteraction.Release(current))
                }
            }

            DpadPressEffect.CancelPress -> {
                val current = activePress.value ?: return
                activePress.value = null
                coroutineScope.launch {
                    interactionSource.emit(PressInteraction.Cancel(current))
                }
            }

            null -> Unit
        }
    }

    DisposableEffect(app.packageName) {
        onDispose {
            keyHandler.resetOnFocusLost()
            val pending = activePress.value
            activePress.value = null
            if (pending != null) {
                interactionSource.tryEmit(PressInteraction.Cancel(pending))
            }
        }
    }

    LaunchedEffect(isBeingMoved, indexInContainer) {
        if (isBeingMoved) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    val isBannerMode = metrics.shape == AppIconShape.BANNER || metrics.shape == AppIconShape.SOFT_RECTANGLE
    val preferBanner = isBannerMode && app.hasTvBanner
    val padNonAdaptiveIcon = !isBannerMode
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val scheme = LocalPureGVisualScheme.current
    // Ícones sempre com as cores originais, em todos os temas.
    val iconColorFilter: ColorFilter? = null

    val iconRequest = remember(
        app.packageName,
        app.activityName,
        preferBanner,
        padNonAdaptiveIcon,
        metrics.shape,
        metrics.targetWidthPx,
        metrics.targetHeightPx,
        performanceProfile.ultraLightActive,
        performanceProfile.preferRgb565,
    ) {
        val (targetW, targetH) = metrics.resolvePixelTargets(
            preferBanner = preferBanner,
            ultraLightActive = performanceProfile.ultraLightActive,
        )
        AppIconRequest(
            packageName = app.packageName,
            activityName = app.activityName,
            preferBanner = preferBanner,
            targetWidthPx = targetW,
            targetHeightPx = targetH,
            preferRgb565 = performanceProfile.preferRgb565,
            padNonAdaptiveIcon = padNonAdaptiveIcon,
        )
    }

    val cardShape = metrics.shape.composeShape()
    val nothingPalette = LocalNothingPalette.current
    val glassPalette = LocalGlassPalette.current
    val isNothingTheme = scheme.profile.isNothing
    val isGlassTheme = scheme.profile.isGlass
    val useWhiteSpecularRing = scheme.profile == PureGDesignProfile.GLASS_CRISTAL
    val dominantAccentEnabled = LocalDominantIconAccentEnabled.current
    val focusRingPrimary = when {
        isGlassTheme -> glassPalette.focusRingColor
        useWhiteSpecularRing -> Color.White
        !dominantAccentEnabled -> scheme.itemFocusedBorder
        else -> appAccents.primaryColor
    }
    val focusRingSecondary = when {
        isGlassTheme -> glassPalette.focusRingColor.copy(alpha = 0.80f)
        useWhiteSpecularRing -> Color.White
        !dominantAccentEnabled -> scheme.primary
        else -> appAccents.secondaryColor
    }
    val moveBorder = remember(isBeingMoved, cardShape, scheme.success, scheme.focusBorderWidth) {
        Border(
            border = BorderStroke(scheme.focusBorderWidth, scheme.success),
            shape = cardShape,
        )
    }
    val widthModifier = if (fillAvailableWidth) {
        modifier.fillMaxWidth()
    } else {
        modifier.width(metrics.rowCardWidth)
    }

    Column(
        modifier = widthModifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = if (isBannerMode) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(metrics.shape.aspectRatio),
        ) {
            Surface(
                onClick = {
                    if (isBeingMoved) {
                        onFinishMove()
                    } else {
                        onClick()
                    }
                },
                onLongClick = {
                    if (!isBeingMoved) {
                        onLongClick()
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focusRequester)
                    .then(surfaceModifier)
                    .onFocusChanged { focusState ->
                        isFocused = focusState.isFocused
                        if (!focusState.isFocused) {
                            dispatchPressEffect(keyHandler.resetOnFocusLost())
                        }
                    }
                    .onPreviewKeyEvent { keyEvent ->
                        val outcome = keyHandler.onPreviewKeyEvent(
                            event = keyEvent,
                            isBeingMoved = isBeingMoved,
                            gridColumns = gridColumns,
                            isRtl = isRtl,
                        )
                        dispatchPressEffect(outcome.pressEffect)
                        when (val action = outcome.action) {
                            AppTileKeyAction.Click -> onClick()
                            AppTileKeyAction.FinishMove -> onFinishMove()
                            AppTileKeyAction.LongClick -> onLongClick()
                            is AppTileKeyAction.MoveDelta -> onMoveDelta(action.delta)
                            null -> Unit
                        }
                        outcome.consumed
                    },
                shape = ClickableSurfaceDefaults.shape(shape = cardShape),
                colors = TvFocusDefaults.cardColors(
                    containerColor = when {
                        isBeingMoved -> scheme.itemSelectedBg
                        // Glass (ideia3) e Material (ideia3): superfície limpa em repouso, acende no foco.
                        (isGlassTheme || scheme.profile.isMaterial) && !isFocused -> Color.Transparent
                        isNothingTheme -> nothingPalette.surfaceCard
                        else -> scheme.cardSurface
                    },
                    focusedContainerColor = when {
                        isBeingMoved -> scheme.itemSelectedBg
                        isNothingTheme -> nothingPalette.focusBg
                        else -> scheme.itemFocusedBg
                    },
                ),
                border = if (isBeingMoved) {
                    ClickableSurfaceDefaults.border(
                        border = moveBorder,
                        focusedBorder = moveBorder,
                        pressedBorder = moveBorder,
                    )
                } else if (isGlassTheme) {
                    // Glass (ideia3): sem moldura em repouso; acende com anel cristalino no foco.
                    val glassFocusRing = Border(
                        border = BorderStroke(scheme.focusBorderWidth, glassPalette.focusRingColor),
                        shape = cardShape,
                    )
                    ClickableSurfaceDefaults.border(
                        border = Border.None,
                        focusedBorder = glassFocusRing,
                        pressedBorder = glassFocusRing,
                    )
                } else if (isNothingTheme) {
                    // Cartões de Apps Nothing (ideia1 · Moldura 1dp + Tabular):
                    // moldura seca 1.dp em repouso e borda/inversão nítida no foco.
                    val nothingRestingBorder = Border(
                        border = BorderStroke(1.dp, nothingPalette.borderSoft),
                        shape = cardShape,
                    )
                    val nothingFocusBorder = Border(
                        border = BorderStroke(2.dp, nothingPalette.borderStrong),
                        shape = cardShape,
                    )
                    ClickableSurfaceDefaults.border(
                        border = nothingRestingBorder,
                        focusedBorder = nothingFocusBorder,
                        pressedBorder = nothingFocusBorder,
                    )
                } else if (dominantAccentEnabled && !isGlassTheme && !isNothingTheme) {
                    val accentBorder = Border(
                        border = BorderStroke(scheme.focusBorderWidth, focusRingPrimary),
                        shape = cardShape,
                    )
                    ClickableSurfaceDefaults.border(
                        border = Border.None,
                        focusedBorder = accentBorder,
                        pressedBorder = accentBorder,
                    )
                } else {
                    TvFocusDefaults.expressiveCardBorder(shape = cardShape)
                },
                scale = TvFocusDefaults.cardScale(isBanner = isBannerMode),
                glow = TvFocusDefaults.cardGlow(),
                interactionSource = interactionSource,
            ) {
                val cornerDp = when (metrics.shape) {
                    AppIconShape.BANNER -> 14.dp
                    AppIconShape.SQUARE -> 16.dp
                    AppIconShape.SQUIRCLE -> 22.dp
                    AppIconShape.SOFT_RECTANGLE -> 22.dp
                    AppIconShape.CIRCLE -> 0.dp
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .expressiveFocusChrome(
                            isFocused = isFocused && !isBeingMoved,
                            cornerRadius = cornerDp,
                            isCircle = metrics.shape == AppIconShape.CIRCLE,
                            accentPrimary = focusRingPrimary,
                            accentSecondary = focusRingSecondary,
                            drawUnfocusedHairline = false,
                        )
                        .clip(cardShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (preferBanner && metrics.shape == AppIconShape.BANNER) {
                        AsyncImage(
                            model = iconRequest,
                            contentDescription = app.label,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.Center,
                            colorFilter = iconColorFilter,
                            onSuccess = {
                                appAccents = AdaptiveAccentCache.get(app.packageName)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (preferBanner) {
                        AsyncImage(
                            model = iconRequest,
                            contentDescription = app.label,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.Center,
                            colorFilter = iconColorFilter,
                            filterQuality = FilterQuality.High,
                            onSuccess = {
                                appAccents = AdaptiveAccentCache.get(app.packageName)
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (isBannerMode) {
                        val topIconPadding = metrics.fallbackBannerIconPadding
                        val bottomIconPadding = metrics.fallbackBannerIconPadding
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    scheme.cardSurface,
                                )
                                .padding(
                                    start = metrics.fallbackBannerIconPadding,
                                    end = metrics.fallbackBannerIconPadding,
                                    top = topIconPadding,
                                    bottom = bottomIconPadding,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = iconRequest,
                                contentDescription = app.label,
                                contentScale = ContentScale.Fit,
                                alignment = Alignment.Center,
                                colorFilter = iconColorFilter,
                                onSuccess = {
                                appAccents = AdaptiveAccentCache.get(app.packageName)
                            },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    scheme.cardSurface,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = iconRequest,
                                contentDescription = app.label,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.Center,
                                colorFilter = iconColorFilter,
                                filterQuality = FilterQuality.High,
                                onSuccess = {
                                    appAccents = AdaptiveAccentCache.get(app.packageName)
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    if (isFocused && !isBeingMoved && !app.hasLeanbackLauncher && metrics.shape != AppIconShape.CIRCLE) {
                        val badgeBg = when {
                            isNothingTheme && isFocused -> nothingPalette.badgeMobileFocusedBg
                            isNothingTheme -> nothingPalette.badgeMobileBg
                            isGlassTheme && scheme.isDay -> Color(0xF0FFFFFF)
                            isGlassTheme -> Color(0xEB181818)
                            else -> scheme.surfaceContainerLow.copy(alpha = 0.92f)
                        }
                        val badgeFg = when {
                            isNothingTheme && isFocused -> nothingPalette.badgeMobileFocusedFg
                            isNothingTheme -> nothingPalette.badgeMobileFg
                            isGlassTheme && scheme.isDay -> scheme.onSurface
                            isGlassTheme -> Color.White
                            else -> scheme.primary
                        }
                        val badgeBorder = when {
                            isNothingTheme && isFocused -> nothingPalette.badgeMobileFocusedBorder
                            isNothingTheme -> nothingPalette.badgeMobileBorder
                            isGlassTheme && scheme.isDay -> scheme.onSurface.copy(alpha = 0.20f)
                            isGlassTheme -> Color.White.copy(alpha = 0.28f)
                            else -> null
                        }
                        PureGStatusPill(
                            text = stringResource(R.string.apps_badge_mobile),
                            containerColor = badgeBg,
                            contentColor = badgeFg,
                            borderColor = badgeBorder,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(if (metrics.size == AppIconSize.SMALL) 6.dp else 8.dp),
                        )
                    }
                }
            }

            if (isNothingTheme && isFocused && !isBeingMoved) {
                // Cartões de Apps Nothing (ideia1 · Moldura 1dp + Tabular): indicador #D71921 no foco.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(if (metrics.shape == AppIconShape.CIRCLE) 6.dp else 8.dp)
                        .size(8.dp)
                        .background(nothingPalette.accentPrimary, CircleShape)
                        .zIndex(2f),
                )
            }

            if (isBeingMoved) {
                PureGStatusPill(
                    text = stringResource(R.string.apps_move_mode_indicator),
                    containerColor = if (isNothingTheme) scheme.primary else scheme.successContainer,
                    contentColor = if (isNothingTheme) scheme.onPrimary else scheme.success,
                    modifier = Modifier
                        .align(if (metrics.shape == AppIconShape.CIRCLE) Alignment.BottomCenter else Alignment.TopEnd)
                        .padding(if (metrics.shape == AppIconShape.CIRCLE) 2.dp else 8.dp)
                        .zIndex(1f),
                )
            } else if (showFavoriteBadge && app.isFavorite) {
                val badgePadding = if (metrics.shape == AppIconShape.CIRCLE) 4.dp else 8.dp
                val badgeBgColor = when {
                    scheme.profile.isMaterial -> Color(0xFF131314).copy(alpha = 0.88f)
                    scheme.profile.isGlass -> Color(0xFF101418).copy(alpha = 0.84f)
                    else -> Color(0xFF0B0B0D).copy(alpha = 0.86f)
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(badgePadding)
                        .zIndex(1f)
                        .size(20.dp)
                        .background(
                            color = badgeBgColor,
                            shape = CircleShape,
                        )
                        .then(
                            if (metrics.shape == AppIconShape.CIRCLE) {
                                Modifier.border(
                                    width = 1.dp,
                                    color = scheme.surfaceContainerHigh,
                                    shape = CircleShape,
                                )
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = if (isNothingTheme) scheme.primary else scheme.success,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }

            if (!isBeingMoved && !app.hasLeanbackLauncher && metrics.shape == AppIconShape.CIRCLE) {
                val badgeBg = when {
                    isNothingTheme && isFocused -> nothingPalette.badgeMobileFocusedBg
                    isNothingTheme -> nothingPalette.badgeMobileBg
                    isGlassTheme && scheme.isDay -> Color(0xF0FFFFFF)
                    isGlassTheme -> Color(0xEB181818)
                    else -> scheme.surfaceContainerLow.copy(alpha = 0.92f)
                }
                val badgeFg = when {
                    isNothingTheme && isFocused -> nothingPalette.badgeMobileFocusedFg
                    isNothingTheme -> nothingPalette.badgeMobileFg
                    isGlassTheme && scheme.isDay -> scheme.onSurface
                    isGlassTheme -> Color.White
                    else -> scheme.primary
                }
                val badgeBorder = when {
                    isNothingTheme && isFocused -> nothingPalette.badgeMobileFocusedBorder
                    isNothingTheme -> nothingPalette.badgeMobileBorder
                    isGlassTheme && scheme.isDay -> scheme.onSurface.copy(alpha = 0.20f)
                    isGlassTheme -> Color.White.copy(alpha = 0.28f)
                    else -> null
                }
                PureGStatusPill(
                    text = stringResource(R.string.apps_badge_mobile),
                    containerColor = badgeBg,
                    contentColor = badgeFg,
                    borderColor = badgeBorder,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp)
                        .zIndex(1f),
                )
            }
        }

        if (showLabel) {
            // Cartões de Apps Nothing (ideia1 · Moldura 1dp + Tabular): etiqueta tabular sempre visível e legível.
            val labelStyle = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = if (isNothingTheme) scheme.labelFont else MaterialTheme.typography.bodyMedium.fontFamily,
                fontSize = if (isNothingTheme) 12.sp else MaterialTheme.typography.bodyMedium.fontSize,
                fontFeatureSettings = if (isNothingTheme) "tnum" else null,
                fontWeight = FontWeight.Medium,
            )

            val resolvedLabelColor = if (isFocused) {
                focusedLabelColorOverride ?: scheme.focusedWallpaperText
            } else {
                labelColorOverride ?: scheme.wallpaperText
            }
            val useLightContainerShadow = labelBackdropColor != null ||
                (labelColorOverride != null &&
                    isGlassTheme &&
                    glassPalette.isLightCapsuleSurface)
            val labelText: @Composable (Modifier) -> Unit = { textModifier ->
                Text(
                    text = if (isNothingTheme) app.label.uppercase() else app.label,
                    style = labelStyle.copy(
                        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                        shadow = if (useLightContainerShadow) {
                            androidx.compose.ui.graphics.Shadow.None
                        } else {
                            scheme.wallpaperTextShadow
                        },
                    ),
                    color = resolvedLabelColor,
                    textAlign = if (isBannerMode) TextAlign.Start else TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                    modifier = textModifier,
                )
            }
            if (labelBackdropColor != null) {
                val pillShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .background(labelBackdropColor, pillShape)
                        .then(
                            if (labelBackdropBorderColor != null) {
                                Modifier.border(0.75.dp, labelBackdropBorderColor, pillShape)
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    contentAlignment = if (isBannerMode) Alignment.CenterStart else Alignment.Center,
                ) {
                    labelText(Modifier)
                }
            } else {
                labelText(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                )
            }
        }
    }
}
