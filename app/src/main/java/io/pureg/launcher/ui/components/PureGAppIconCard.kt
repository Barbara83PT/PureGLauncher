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
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import io.pureg.launcher.feature.apps.MonochromeBadgeContainer
import io.pureg.launcher.feature.apps.MonochromeBadgeContent
import io.pureg.launcher.feature.apps.MonochromeTileBackground
import io.pureg.launcher.feature.apps.MonochromeTileBackgroundFocused
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.LocalDominantIconAccentEnabled
import io.pureg.launcher.ui.theme.LocalGlassPalette
import io.pureg.launcher.ui.theme.LocalNothingPalette
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingVariant
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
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
    fillAvailableWidth: Boolean = false,
    labelColorOverride: Color? = null,
    focusedLabelColorOverride: Color? = null,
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

    // Monocromia global "preto sobre branco" (MONOCHROME_ADAPTIVE): o bitmap chega sempre
    // original do Coil e o filtro é aplicado apenas em draw-time (ColorFilter.colorMatrix).
    // activeTheme/activeGlassVariant são State observáveis, pelo que a troca de variante
    // recompõe o cartão imediatamente — OBSIDIAN_ORIGINAL/TV Material/Nothing OS ficam sem filtro.
    val monochromeActive = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
        PureGTokens.activeGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE
    val monochromeTile = monochromeActive && !preferBanner
    // Ícones SEMPRE com as cores originais, em todos os temas e variantes Liquid Glass.
    // O filtro monocromático foi removido deste cartão (dock e grelha); a estética
    // monocromática aplica-se apenas aos restantes elementos da UI (vidro, menus, etc.).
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
            monochromeActive = monochromeActive,
        )
    }

    val cardShape = metrics.shape.composeShape()
    val nothingPalette = LocalNothingPalette.current
    val glassPalette = LocalGlassPalette.current
    val isNothingTheme = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val isGlassTheme = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS
    val useWhiteSpecularRing = isGlassTheme &&
        (PureGTokens.activeGlassVariant == LiquidGlassVariant.CLEAR_GLASS ||
            PureGTokens.activeGlassVariant == LiquidGlassVariant.OBSIDIAN_ORIGINAL)
    val dominantAccentEnabled = LocalDominantIconAccentEnabled.current
    val monoRingColor = PureGTokens.OnSurface
    val focusRingPrimary = when {
        monochromeActive -> monoRingColor
        isNothingTheme && nothingPalette.variant == NothingVariant.MONO -> nothingPalette.focusRingColor
        isNothingTheme && nothingPalette.variant == NothingVariant.GLYPH -> nothingPalette.focusRingColor
        isGlassTheme -> glassPalette.focusRingColor
        useWhiteSpecularRing -> Color.White
        !dominantAccentEnabled -> PureGTokens.BorderFocused
        else -> appAccents.primaryColor
    }
    val focusRingSecondary = when {
        monochromeActive -> monoRingColor.copy(alpha = 0.72f)
        isNothingTheme && nothingPalette.variant == NothingVariant.MONO -> nothingPalette.focusRingColor
        isNothingTheme && nothingPalette.variant == NothingVariant.GLYPH -> nothingPalette.focusRingColor
        isGlassTheme && glassPalette.variant == LiquidGlassVariant.OBSIDIAN_ORIGINAL -> PureGTokens.BrandCyan
        isGlassTheme -> glassPalette.focusRingColor.copy(alpha = 0.80f)
        useWhiteSpecularRing -> Color.White
        !dominantAccentEnabled -> PureGColors.Primary
        else -> appAccents.secondaryColor
    }
    val moveBorder = remember(isBeingMoved, cardShape) {
        Border(
            border = BorderStroke(2.5.dp, PureGColors.Secondary),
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
                        monochromeTile -> MonochromeTileBackground
                        isBeingMoved -> PureGColors.SurfaceSelected
                        else -> PureGColors.SurfaceContainer
                    },
                    focusedContainerColor = when {
                        monochromeTile -> MonochromeTileBackgroundFocused
                        isBeingMoved -> PureGColors.SurfaceSelected
                        else -> PureGColors.SurfaceHigh
                    },
                ),
                border = if (isBeingMoved) {
                    ClickableSurfaceDefaults.border(
                        border = moveBorder,
                        focusedBorder = moveBorder,
                        pressedBorder = moveBorder,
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
                    AppIconShape.SQUARE -> 18.dp
                    AppIconShape.SQUIRCLE -> 24.dp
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
                            drawUnfocusedHairline = !isBeingMoved,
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
                        // Auditoria B2: banner wide (ex.: TizenTube) num mosaico não-16:9
                        // (SQUARE/SQUIRCLE/SOFT_RECTANGLE/CIRCLE) passa a Fit com fundo
                        // limpo e padding, em vez de Crop cortar as extremidades.
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (monochromeTile) {
                                        MonochromeTileBackground
                                    } else {
                                        PureGColors.SurfaceContainer
                                    },
                                )
                                .padding(horizontal = 10.dp, vertical = 12.dp),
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
                    } else if (isBannerMode) {
                        val reserveBadgeTop = !isBeingMoved && !app.hasLeanbackLauncher
                        val topIconPadding = if (reserveBadgeTop) {
                            when (metrics.size) {
                                AppIconSize.SMALL -> 24.dp
                                AppIconSize.MEDIUM -> 26.dp
                                AppIconSize.LARGE -> 28.dp
                            }
                        } else {
                            metrics.fallbackBannerIconPadding
                        }
                        val bottomIconPadding = if (reserveBadgeTop) {
                            (metrics.fallbackBannerIconPadding - 6.dp).coerceAtLeast(6.dp)
                        } else {
                            metrics.fallbackBannerIconPadding
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    if (monochromeTile) {
                                        MonochromeTileBackground
                                    } else {
                                        PureGColors.SurfaceContainer
                                    },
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
                                    if (monochromeTile) {
                                        MonochromeTileBackground
                                    } else {
                                        PureGColors.SurfaceContainer
                                    },
                                )
                                .then(
                                    if (app.hasTvBanner) {
                                        Modifier.padding(6.dp)
                                    } else {
                                        Modifier
                                    },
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
                    }

                    if (!isBeingMoved && !app.hasLeanbackLauncher && metrics.shape != AppIconShape.CIRCLE) {
                        val badgeBg = when {
                            monochromeTile -> MonochromeBadgeContainer
                            isNothingTheme && isFocused -> nothingPalette.badgeMobileFocusedBg
                            isNothingTheme -> nothingPalette.badgeMobileBg
                            isGlassTheme -> MonochromeBadgeContainer.copy(alpha = 0.92f)
                            else -> PureGColors.SurfaceLow.copy(alpha = 0.92f)
                        }
                        val badgeFg = when {
                            monochromeTile -> MonochromeBadgeContent
                            isNothingTheme && isFocused -> nothingPalette.badgeMobileFocusedFg
                            isNothingTheme -> nothingPalette.badgeMobileFg
                            isGlassTheme -> MonochromeBadgeContent
                            else -> PureGColors.Primary
                        }
                        val badgeBorder = when {
                            isNothingTheme && isFocused -> nothingPalette.badgeMobileFocusedBorder
                            isNothingTheme -> nothingPalette.badgeMobileBorder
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

            if (isBeingMoved) {
                PureGStatusPill(
                    text = stringResource(R.string.apps_move_mode_indicator),
                    containerColor = PureGColors.SecondaryContainer,
                    contentColor = PureGColors.Secondary,
                    modifier = Modifier
                        .align(if (metrics.shape == AppIconShape.CIRCLE) Alignment.BottomCenter else Alignment.TopEnd)
                        .padding(if (metrics.shape == AppIconShape.CIRCLE) 2.dp else 8.dp)
                        .zIndex(1f),
                )
            } else if (showFavoriteBadge && app.isFavorite) {
                val badgePadding = if (metrics.shape == AppIconShape.CIRCLE) 4.dp else 8.dp
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(badgePadding)
                        .zIndex(1f)
                        .size(20.dp)
                        .background(
                            color = if (monochromeTile) {
                                MonochromeTileBackground.copy(alpha = 0.96f)
                            } else {
                                PureGColors.Background.copy(alpha = 0.88f)
                            },
                            shape = CircleShape,
                        )
                        .then(
                            if (metrics.shape == AppIconShape.CIRCLE) {
                                Modifier.border(
                                    width = 1.dp,
                                    color = PureGColors.SurfaceHigh,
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
                        tint = PureGColors.Secondary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }

            if (!isBeingMoved && !app.hasLeanbackLauncher && metrics.shape == AppIconShape.CIRCLE) {
                val badgeBg = when {
                    monochromeTile -> MonochromeBadgeContainer
                    isNothingTheme && isFocused -> nothingPalette.badgeMobileFocusedBg
                    isNothingTheme -> nothingPalette.badgeMobileBg
                    isGlassTheme -> MonochromeBadgeContainer.copy(alpha = 0.92f)
                    else -> PureGColors.SurfaceLow.copy(alpha = 0.92f)
                }
                val badgeFg = when {
                    monochromeTile -> MonochromeBadgeContent
                    isNothingTheme && isFocused -> nothingPalette.badgeMobileFocusedFg
                    isNothingTheme -> nothingPalette.badgeMobileFg
                    isGlassTheme -> MonochromeBadgeContent
                    else -> PureGColors.Primary
                }
                val badgeBorder = when {
                    isNothingTheme && isFocused -> nothingPalette.badgeMobileFocusedBorder
                    isNothingTheme -> nothingPalette.badgeMobileBorder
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

        val labelStyle = if (metrics.size == AppIconSize.SMALL) {
            MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        } else {
            MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
            )
        }

        val resolvedLabelColor = if (isFocused) {
            focusedLabelColorOverride ?: PureGTokens.FocusedWallpaperText
        } else {
            labelColorOverride ?: PureGTokens.WallpaperText
        }
        val useLightContainerShadow = labelColorOverride != null &&
            isGlassTheme &&
            glassPalette.isLightCapsuleSurface
        Text(
            text = app.label,
            style = labelStyle.copy(
                fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Medium,
                shadow = if (useLightContainerShadow) {
                    androidx.compose.ui.graphics.Shadow.None
                } else {
                    PureGTokens.TextShadow
                },
            ),
            color = resolvedLabelColor,
            textAlign = if (isBannerMode) TextAlign.Start else TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
        )
    }
}
