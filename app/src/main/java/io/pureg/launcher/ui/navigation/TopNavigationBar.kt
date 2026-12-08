package io.pureg.launcher.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.media.NowPlayingState
import io.pureg.launcher.ui.components.DynamicMediaIsland
import io.pureg.launcher.ui.components.FocusSelectionDebouncer
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.autoSelectOnFocus
import io.pureg.launcher.ui.components.rememberFocusSelectionDebouncer
import io.pureg.launcher.ui.glass.liquidGlassBackground
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.LocalGlassPalette
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.topBarCapsuleShapeForTheme
import io.pureg.launcher.ui.theme.TvFocusDefaults

/**
 * Barra de navegação superior (TopBar) redesenhada estilo tvOS / Expressive:
 * - Gradiente vertical (#090C12 -> transparente, 88.dp) atrás da barra para o scroll desaparecer suavemente
 * - Padding horizontal global de 48.dp
 * - Cápsula flutuante à esquerda (CircleShape, #151B26 a 88%) com Início, Continuar a Ver, Widgets, Aplicações
 * - 3 estados visuais nítidos por aba e para o botão de Definições:
 *   1) Normal (sem foco nem seleção): texto/ícone discreto, fundo neutro/transparente
 *   2) Selecionada sem foco (foco nos conteúdos abaixo): destaque neutro discreto, sem cor gradiente permanente
 *   3) Focada pelo comando: cápsula com gradiente PureG (`ActionGradient`), texto/ícone branco e contorno nítido (`BorderFocused`)
 * - À direita isolado: botão circular com ícone de Definições (sem texto)
 */
@Composable
fun TopNavigationBar(
    currentDestination: LauncherDestination,
    onSelectDestination: (LauncherDestination) -> Unit,
    modifier: Modifier = Modifier,
    settingsIconFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    settingsDownFocusRequester: FocusRequester? = downFocusRequester,
    tabFocusRequesters: Map<LauncherDestination, FocusRequester> = emptyMap(),
    nowPlaying: NowPlayingState? = null,
    onMediaPlayPause: () -> Unit = {},
    onMediaSkipPrevious: () -> Unit = {},
    onMediaSkipNext: () -> Unit = {},
    onOpenNowPlayingApp: () -> Unit = {},
    showWidgetsTab: Boolean = true,
    showVpnButton: Boolean = true,
    isVpnActive: Boolean = false,
    onVpnClick: () -> Unit = {},
    isWatchNextEdgeToEdge: Boolean = false,
    hasAvailableUpdateBadge: Boolean = false,
) {
    val glassPalette = LocalGlassPalette.current
    val darkCinemaTopBar = isWatchNextEdgeToEdge &&
        PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
        !glassPalette.isNight
    val resolvedCapsuleBg = if (darkCinemaTopBar) {
        Color(0xB80E121C)
    } else {
        PureGColors.TopBarFloatingBackground
    }
    val resolvedCapsuleBorder = if (darkCinemaTopBar) {
        Color(0x42FFFFFF)
    } else {
        PureGTokens.BorderStrong
    }
    val primaryTabs = remember(showWidgetsTab) {
        LauncherDestination.primaryTabs.filter { it != LauncherDestination.WIDGETS || showWidgetsTab }
    }
    val fallbackHomeFocusRequester = remember { FocusRequester() }
    val homeFocusRequester = tabFocusRequesters[LauncherDestination.HOME] ?: fallbackHomeFocusRequester
    val dynamicIslandFocusRequester = remember { FocusRequester() }
    var initialFocusRequested by remember { mutableStateOf(false) }
    var isVpnButtonFocused by remember { mutableStateOf(false) }
    var isSettingsButtonFocused by remember { mutableStateOf(false) }
    val isUtilityIconFocused = isVpnButtonFocused || isSettingsButtonFocused
    val navDebouncer = rememberFocusSelectionDebouncer()

    LaunchedEffect(Unit) {
        if (!initialFocusRequested) {
            initialFocusRequested = true
            runCatching { homeFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(currentDestination) {
        navDebouncer.cancel()
    }

    Box(
        modifier = modifier.fillMaxWidth(),
    ) {
        // Mantém o brilho natural do topo da imagem (idêntico ao Ecrã de Bloqueio);
        // só aplica scrim subtil no modo cinema escuro do Hero.
        if (darkCinemaTopBar && PureGTokens.HudScrimTop != Color.Transparent) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                PureGTokens.HudScrimTop,
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Cápsula flutuante à esquerda (Liquid Glass 2.0 em API 33+, tonal leve no fallback)
            val resolvedSettingsRequester = settingsIconFocusRequester ?: tabFocusRequesters[LauncherDestination.SETTINGS]
            val vpnFocusRequester = remember { FocusRequester() }
            val rightOfLeftClusterRequester = if (showVpnButton) vpnFocusRequester else resolvedSettingsRequester
            val lastPrimaryDestination = primaryTabs.lastOrNull()
            val lastPrimaryTabRequester = if (lastPrimaryDestination == LauncherDestination.HOME) {
                homeFocusRequester
            } else if (lastPrimaryDestination != null) {
                tabFocusRequesters[lastPrimaryDestination]
            } else {
                null
            }

            val capsuleShape = topBarCapsuleShapeForTheme(PureGTokens.activeTheme)
            Row(
                modifier = Modifier
                    .liquidGlassBackground(
                        shape = capsuleShape,
                        cornerRadius = if (PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS) 12.dp else 24.dp,
                        isCircle = false,
                        fallbackColor = resolvedCapsuleBg,
                        baseTintColor = PureGTokens.SurfacePanel,
                        interiorAlpha = 0.84f,
                        interiorMix = 0.66f,
                        bezelDp = 12.dp,
                        refractDp = 12.dp,
                    )
                    .border(
                        width = 1.dp,
                        color = resolvedCapsuleBorder,
                        shape = capsuleShape,
                    )
                    .padding(all = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                primaryTabs.forEach { destination ->
                    val requesterForTab = if (destination == LauncherDestination.HOME) {
                        homeFocusRequester
                    } else {
                        tabFocusRequesters[destination]
                    }
                    val targetRightRequester = if (destination == lastPrimaryDestination) {
                        if (nowPlaying != null) dynamicIslandFocusRequester else rightOfLeftClusterRequester
                    } else {
                        null
                    }
                    val layoutDirection = LocalLayoutDirection.current
                    val tabModifier = (if (requesterForTab != null) {
                        Modifier.focusRequester(requesterForTab)
                    } else {
                        Modifier
                    }).then(
                        if (downFocusRequester != null || targetRightRequester != null) {
                            Modifier.focusProperties {
                                if (downFocusRequester != null) {
                                    down = downFocusRequester
                                }
                                applyHorizontalFocus(
                                    layoutDirection = layoutDirection,
                                    end = targetRightRequester,
                                )
                            }
                        } else {
                            Modifier
                        },
                    )

                    TopBarNavigationTab(
                        destination = destination,
                        selected = currentDestination == destination,
                        debouncer = navDebouncer,
                        darkCinemaTopBar = darkCinemaTopBar,
                        suppressSelectedPill = isUtilityIconFocused,
                        onClick = { onSelectDestination(destination) },
                        modifier = tabModifier,
                    )
                }
            }

            // Ilha Dinâmica global ao centro da barra superior quando houver media ativo
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = nowPlaying != null,
                    enter = fadeIn() + scaleIn(initialScale = 0.92f),
                    exit = fadeOut() + scaleOut(targetScale = 0.92f),
                ) {
                    val activeMedia = nowPlaying ?: return@AnimatedVisibility
                    DynamicMediaIsland(
                        state = activeMedia,
                        onPlayPause = onMediaPlayPause,
                        onSkipPrevious = onMediaSkipPrevious,
                        onSkipNext = onMediaSkipNext,
                        onOpenApp = onOpenNowPlayingApp,
                        collapsedFocusRequester = dynamicIslandFocusRequester,
                        leftFocusRequester = lastPrimaryTabRequester,
                        rightFocusRequester = rightOfLeftClusterRequester,
                        downFocusRequester = downFocusRequester,
                    )
                }
            }

            // À direita (ou esquerda em RTL): botão circular de VPN + Definições
            val topBarLayoutDirection = LocalLayoutDirection.current
            val leftOfRightControlsRequester = if (nowPlaying != null) {
                dynamicIslandFocusRequester
            } else {
                lastPrimaryTabRequester
            }
            if (showVpnButton) {
                TopBarVpnIconButton(
                    isVpnActive = isVpnActive,
                    onClick = onVpnClick,
                    darkCinemaTopBar = darkCinemaTopBar,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .focusRequester(vpnFocusRequester)
                        .onFocusChanged { state ->
                            isVpnButtonFocused = state.isFocused
                            navDebouncer.notifyManualItemFocus(
                                key = "topbar_vpn",
                                isFocused = state.isFocused,
                            )
                        }
                        .focusProperties {
                            if (settingsDownFocusRequester != null) {
                                down = settingsDownFocusRequester
                            }
                            applyHorizontalFocus(
                                layoutDirection = topBarLayoutDirection,
                                start = leftOfRightControlsRequester,
                                end = resolvedSettingsRequester,
                            )
                        },
                )
            }

            val leftOfSettingsRequester = if (showVpnButton) vpnFocusRequester else leftOfRightControlsRequester
            val settingsModifier = (if (resolvedSettingsRequester != null) {
                Modifier.focusRequester(resolvedSettingsRequester)
            } else {
                Modifier
            }).onFocusChanged { state ->
                isSettingsButtonFocused = state.isFocused
                navDebouncer.notifyManualItemFocus(
                    key = LauncherDestination.SETTINGS,
                    isFocused = state.isFocused,
                )
            }.focusProperties {
                if (settingsDownFocusRequester != null) {
                    down = settingsDownFocusRequester
                }
                applyHorizontalFocus(
                    layoutDirection = topBarLayoutDirection,
                    start = leftOfSettingsRequester,
                )
            }
            SettingsIconButton(
                selected = currentDestination == LauncherDestination.SETTINGS,
                debouncer = navDebouncer,
                darkCinemaTopBar = darkCinemaTopBar,
                hasAvailableUpdateBadge = hasAvailableUpdateBadge,
                onClick = { onSelectDestination(LauncherDestination.SETTINGS) },
                modifier = settingsModifier,
            )
        }
    }
}

@Composable
private fun TopBarNavigationTab(
    destination: LauncherDestination,
    selected: Boolean,
    debouncer: FocusSelectionDebouncer,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    darkCinemaTopBar: Boolean = false,
    suppressSelectedPill: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    val visuallySelected = debouncer.isVisuallySelected(
        key = destination,
        isSelected = selected,
    )
    val showGradientColor = isFocused
    val isNeutralSelected = visuallySelected && !isFocused && !suppressSelectedPill
    val normalTextColor = if (darkCinemaTopBar) Color(0xFFCBD5E1) else PureGColors.TopBarTabNormalText
    val selectedTextColor = if (darkCinemaTopBar) Color.White else PureGColors.TopBarTabSelectedText
    val selectedBgColor = if (darkCinemaTopBar) Color(0x2EFFFFFF) else PureGColors.TopBarTabSelectedBackground
    val focusedTextColor = PureGColors.TopBarTabFocusedText

    Surface(
        selected = visuallySelected,
        onClick = { debouncer.confirmNow(onClick) },
        modifier = modifier.autoSelectOnFocus(
            debouncer = debouncer,
            key = destination,
            isSelected = selected,
            onFocusStateChange = { isFocused = it },
            onSelect = onClick,
        ),
        shape = SelectableSurfaceDefaults.shape(shape = topBarCapsuleShapeForTheme(PureGTokens.activeTheme)),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = normalTextColor,
            selectedContainerColor = Color.Transparent,
            selectedContentColor = selectedTextColor,
            focusedContainerColor = Color.Transparent,
            focusedContentColor = focusedTextColor,
            focusedSelectedContainerColor = Color.Transparent,
            focusedSelectedContentColor = focusedTextColor,
            pressedContainerColor = Color.Transparent,
            pressedContentColor = focusedTextColor,
            pressedSelectedContainerColor = Color.Transparent,
            pressedSelectedContentColor = focusedTextColor,
        ),
        border = SelectableSurfaceDefaults.border(
            border = Border.None,
            selectedBorder = Border.None,
            focusedBorder = Border(
                border = BorderStroke(2.5.dp, PureGTokens.FocusBorderBrush),
                shape = topBarCapsuleShapeForTheme(PureGTokens.activeTheme),
            ),
            focusedSelectedBorder = Border(
                border = BorderStroke(2.5.dp, PureGTokens.FocusBorderBrush),
                shape = topBarCapsuleShapeForTheme(PureGTokens.activeTheme),
            ),
        ),
        scale = SelectableSurfaceDefaults.scale(
            focusedScale = 1.0f,
            selectedScale = 1.0f,
            focusedSelectedScale = 1.0f,
        ),
    ) {
        val tabShape = topBarCapsuleShapeForTheme(PureGTokens.activeTheme)
        Box(
            modifier = Modifier
                .then(
                    when {
                        showGradientColor -> Modifier.background(PureGTokens.FocusChipBackgroundBrush, tabShape)
                        isNeutralSelected -> Modifier.background(selectedBgColor, tabShape)
                        else -> Modifier
                    },
                )
                .padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(destination.labelRes),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                color = when {
                    showGradientColor -> focusedTextColor
                    isNeutralSelected -> selectedTextColor
                    else -> normalTextColor
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SettingsIconButton(
    selected: Boolean,
    debouncer: FocusSelectionDebouncer,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    darkCinemaTopBar: Boolean = false,
    hasAvailableUpdateBadge: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    val visuallySelected = debouncer.isVisuallySelected(
        key = LauncherDestination.SETTINGS,
        isSelected = selected,
    )
    val showGradientColor = isFocused
    val isNeutralSelected = visuallySelected && !isFocused
    val normalTextColor = if (darkCinemaTopBar) Color(0xFFCBD5E1) else PureGColors.TopBarTabNormalText
    val selectedTextColor = if (darkCinemaTopBar) Color.White else PureGColors.TopBarTabSelectedText
    val baseBgColor = if (darkCinemaTopBar) Color(0xB80E121C) else PureGColors.TopBarFloatingBackground
    val selectedBgColor = if (darkCinemaTopBar) Color(0x2EFFFFFF) else PureGColors.TopBarTabSelectedBackground
    val borderColor = if (darkCinemaTopBar) Color(0x42FFFFFF) else PureGTokens.BorderStrong

    val btnShape = topBarCapsuleShapeForTheme(PureGTokens.activeTheme)
    val isCircleBtn = PureGTokens.activeTheme != MenuThemeMode.NOTHING_OS

    Surface(
        selected = visuallySelected,
        onClick = { debouncer.confirmNow(onClick) },
        modifier = modifier
            .size(46.dp)
            .then(
                if (!showGradientColor) {
                    Modifier.liquidGlassBackground(
                        shape = btnShape,
                        isCircle = isCircleBtn,
                        fallbackColor = if (isNeutralSelected) {
                            selectedBgColor
                        } else {
                            baseBgColor
                        },
                        baseTintColor = PureGTokens.SurfacePanel,
                        interiorAlpha = 0.84f,
                        interiorMix = 0.66f,
                        bezelDp = 10.dp,
                        refractDp = 10.dp,
                    )
                } else {
                    Modifier
                },
            )
            .onFocusChanged { focusState ->
                isFocused = focusState.isFocused
            },
        shape = SelectableSurfaceDefaults.shape(shape = btnShape),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = normalTextColor,
            selectedContainerColor = Color.Transparent,
            selectedContentColor = selectedTextColor,
            focusedContainerColor = Color.Transparent,
            focusedContentColor = PureGColors.TopBarTabFocusedText,
            focusedSelectedContainerColor = Color.Transparent,
            focusedSelectedContentColor = PureGColors.TopBarTabFocusedText,
            pressedContainerColor = Color.Transparent,
            pressedContentColor = PureGColors.TopBarTabFocusedText,
            pressedSelectedContainerColor = Color.Transparent,
            pressedSelectedContentColor = PureGColors.TopBarTabFocusedText,
        ),
        border = SelectableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, borderColor), shape = btnShape),
            selectedBorder = Border.None,
            focusedBorder = Border(BorderStroke(2.5.dp, PureGTokens.FocusBorderBrush), shape = btnShape),
            focusedSelectedBorder = Border(BorderStroke(2.5.dp, PureGTokens.FocusBorderBrush), shape = btnShape),
        ),
        scale = SelectableSurfaceDefaults.scale(
            focusedScale = 1.0f,
            selectedScale = 1.0f,
            focusedSelectedScale = 1.0f,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    when {
                        showGradientColor -> Modifier.background(PureGTokens.FocusChipBackgroundBrush, btnShape)
                        isNeutralSelected -> Modifier.background(
                            selectedBgColor.copy(alpha = 0.65f),
                            btnShape,
                        )
                        else -> Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.nav_settings),
                tint = when {
                    showGradientColor -> PureGColors.TopBarTabFocusedText
                    isNeutralSelected -> selectedTextColor
                    else -> normalTextColor
                },
                modifier = Modifier.size(22.dp),
            )
            if (hasAvailableUpdateBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 7.dp, end = 7.dp)
                        .size(8.dp)
                        .background(Color(0xFF22C55E), CircleShape)
                        .border(1.dp, Color.White, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun TopBarVpnIconButton(
    isVpnActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    darkCinemaTopBar: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    val btnShape = topBarCapsuleShapeForTheme(PureGTokens.activeTheme)
    val isLightDaySurface = !darkCinemaTopBar &&
        PureGTokens.activeGlassDayPeriod == io.pureg.launcher.feature.wallpaper.domain.DayPeriod.DAY
    val glassPalette = LocalGlassPalette.current
    val isPrismaFocus = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS && glassPalette.usePrismaGradientFocus
    val focusedBg = PureGColors.TopBarTabFocusedBackground
    val focusedBgIsLight = if (isPrismaFocus) {
        false
    } else {
        (0.2126f * focusedBg.red + 0.7152f * focusedBg.green + 0.0722f * focusedBg.blue) > 0.5f
    }
    val useDarkSemanticIcon = if (isFocused) focusedBgIsLight else isLightDaySurface

    // Preserva sempre as cores semânticas de estado da VPN (verde ligada / vermelho desligada)
    // em todos os temas — incluindo Monocromo, Nothing Mono e Material Dia/Noite —
    // ajustando a luminosidade para contraste WCAG tanto em foco como em repouso.
    val statusColor = when {
        isVpnActive && useDarkSemanticIcon -> Color(0xFF15803D)
        isVpnActive -> Color(0xFF22C55E)
        useDarkSemanticIcon -> Color(0xFFDC2626)
        else -> Color(0xFFEF4444)
    }
    val baseBg = if (darkCinemaTopBar) Color(0xB80E121C) else PureGColors.TopBarFloatingBackground
    androidx.tv.material3.Surface(
        onClick = onClick,
        shape = androidx.tv.material3.ClickableSurfaceDefaults.shape(shape = btnShape),
        colors = androidx.tv.material3.ClickableSurfaceDefaults.colors(
            containerColor = baseBg,
            focusedContainerColor = focusedBg,
            contentColor = statusColor,
            focusedContentColor = statusColor,
        ),
        border = androidx.tv.material3.ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.2.dp, statusColor.copy(alpha = 0.78f)), shape = btnShape),
            focusedBorder = Border(BorderStroke(3.dp, PureGTokens.FocusBorderBrush), shape = btnShape),
        ),
        scale = androidx.tv.material3.ClickableSurfaceDefaults.scale(
            focusedScale = 1.0f,
        ),
        modifier = modifier
            .size(44.dp)
            .onFocusChanged { isFocused = it.isFocused },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isFocused && isPrismaFocus) {
                        Modifier.background(PureGTokens.FocusChipBackgroundBrush, btnShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            androidx.tv.material3.Icon(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_shield_clean),
                contentDescription = "VPN",
                tint = statusColor,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}
