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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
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
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.prismaNavBrush

/**
 * Barra de navegação superior fiel aos 9 temas (Dia/Noite) do Stitch:
 * - Zero texto/logótipo «PureG» à esquerda (Regra 3; apenas ponto indicador em Dot/Glyph)
 * - Barra centrada com os 4 separadores obrigatórios: Início · Continuar a Ver · Aplicações · Widgets
 * - Acabamento próprio por família e variante (Material solto/pílula, Glass translúcido/Prisma,
 *   Nothing técnico com linha horizontal atrás e ícones + Spline Sans Mono em maiúsculas)
 * - Distinção estrita D-Pad (Regra 7): Selecionado (1.dp tonal sem anel) vs Focado (3.dp alto contraste + escala 1.03x)
 * - Botão VPN + Definições sempre presentes à direita em todos os separadores principais.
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
    showSearchButton: Boolean = true,
    onSearchClick: () -> Unit = {},
    searchFocusRequester: FocusRequester? = null,
    showNotificationsButton: Boolean = true,
    onNotificationsClick: () -> Unit = {},
    notificationsFocusRequester: FocusRequester? = null,
    notificationsBadgeCount: Int = 0,
    showProfileButton: Boolean = true,
    onProfileClick: () -> Unit = {},
    profileFocusRequester: FocusRequester? = null,
    showVpnButton: Boolean = true,
    isVpnActive: Boolean = false,
    onVpnClick: () -> Unit = {},
    isWatchNextEdgeToEdge: Boolean = false,
    hasAvailableUpdateBadge: Boolean = false,
) {
    val scheme = LocalPureGVisualScheme.current
    val darkCinemaTopBar = isWatchNextEdgeToEdge && !scheme.isDay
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

    val headerContainerModifier = when (scheme.profile) {
        PureGDesignProfile.NOTHING_DOT -> Modifier.background(
            if (scheme.isDay) scheme.surface.copy(alpha = 0.90f) else scheme.surfaceDim.copy(alpha = 0.90f),
        )
        PureGDesignProfile.NOTHING_MONO -> if (scheme.isDay) {
            Modifier.background(scheme.surfaceContainerLowest.copy(alpha = 0.95f))
        } else {
            Modifier
        }
        else -> Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(headerContainerModifier),
    ) {
        if (darkCinemaTopBar && PureGTokens.HudScrimTop != Color.Transparent) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 48.dp, end = 48.dp, top = 24.dp),
        ) {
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
            val topBarLayoutDirection = LocalLayoutDirection.current
            val leftOfRightControlsRequester = if (nowPlaying != null) {
                dynamicIslandFocusRequester
            } else {
                lastPrimaryTabRequester
            }

            val leftSpacerWeight = if (nowPlaying != null) 0.25f else 1f
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 1. Esquerda: espaço livre (Regra 3 — sem texto PureG) ou ponto técnico discreto em Dot/Glyph
                Box(
                    modifier = Modifier.weight(leftSpacerWeight),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    when (scheme.profile) {
                        PureGDesignProfile.NOTHING_DOT -> Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(scheme.error, CircleShape),
                        )
                        PureGDesignProfile.NOTHING_GLYPH -> Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(scheme.onSurface, CircleShape),
                        )
                        else -> Spacer(modifier = Modifier.height(1.dp))
                    }
                }

                // 2. Centro: Barra de navegação adaptada à família e variante ativa
                TopBarNavigationCluster(
                    primaryTabs = primaryTabs,
                    currentDestination = currentDestination,
                    homeFocusRequester = homeFocusRequester,
                    tabFocusRequesters = tabFocusRequesters,
                    lastPrimaryDestination = lastPrimaryDestination,
                    dynamicIslandFocusRequester = dynamicIslandFocusRequester,
                    rightOfLeftClusterRequester = rightOfLeftClusterRequester,
                    downFocusRequester = downFocusRequester,
                    hasNowPlaying = nowPlaying != null,
                    topBarLayoutDirection = topBarLayoutDirection,
                    navDebouncer = navDebouncer,
                    scheme = scheme,
                    darkCinemaTopBar = darkCinemaTopBar,
                    suppressSelectedPill = false,
                    onSelectDestination = onSelectDestination,
                )

                // 3. Direita: Ilha Dinâmica (quando ativa) + VPN + Definições
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                ) {
                    // Selo DEBUG (só em builds debug; não focável, sem impacto em release).
                    io.pureg.launcher.ui.components.DebugBadge()
                    AnimatedVisibility(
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

                    if (showVpnButton) {
                        TopBarVpnIconButton(
                            isVpnActive = isVpnActive,
                            onClick = onVpnClick,
                            scheme = scheme,
                            darkCinemaTopBar = darkCinemaTopBar,
                            modifier = Modifier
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
                                        end = if (showSearchButton) searchFocusRequester else resolvedSettingsRequester,
                                    )
                                },
                        )
                    }

                    if (showSearchButton) {
                        TopBarSearchIconButton(
                            scheme = scheme,
                            onClick = onSearchClick,
                            modifier = Modifier.semantics { testTag = "topbar_search" }
                                .then(if (searchFocusRequester != null) Modifier.focusRequester(searchFocusRequester) else Modifier)
                                .focusProperties {
                                    if (settingsDownFocusRequester != null) {
                                        down = settingsDownFocusRequester
                                    }
                                    applyHorizontalFocus(
                                        layoutDirection = topBarLayoutDirection,
                                        start = if (showVpnButton) vpnFocusRequester else leftOfRightControlsRequester,
                                        end = if (showNotificationsButton) notificationsFocusRequester else if (showProfileButton) profileFocusRequester else resolvedSettingsRequester,
                                    )
                                },
                        )
                    }
                    if (showNotificationsButton) {
                        TopBarUtilityIconButton(
                            scheme = scheme,
                            iconRes = R.drawable.ic_notifications,
                            contentDescription = stringResource(R.string.notifications_title),
                            badgeCount = notificationsBadgeCount,
                            onClick = onNotificationsClick,
                            modifier = Modifier
                                .semantics { testTag = "topbar_notifications" }
                                .then(if (notificationsFocusRequester != null) Modifier.focusRequester(notificationsFocusRequester) else Modifier)
                                .focusProperties {
                                    if (settingsDownFocusRequester != null) down = settingsDownFocusRequester
                                    applyHorizontalFocus(
                                        layoutDirection = topBarLayoutDirection,
                                        start = if (showSearchButton) searchFocusRequester else if (showVpnButton) vpnFocusRequester else leftOfRightControlsRequester,
                                        end = if (showProfileButton) profileFocusRequester else resolvedSettingsRequester,
                                    )
                                },
                        )
                    }
                    if (showProfileButton) {
                        TopBarUtilityIconButton(
                            scheme = scheme,
                            iconRes = R.drawable.ic_person,
                            contentDescription = stringResource(R.string.profiles_title),
                            badgeCount = 0,
                            onClick = onProfileClick,
                            modifier = Modifier
                                .semantics { testTag = "topbar_profile" }
                                .then(if (profileFocusRequester != null) Modifier.focusRequester(profileFocusRequester) else Modifier)
                                .focusProperties {
                                    if (settingsDownFocusRequester != null) down = settingsDownFocusRequester
                                    applyHorizontalFocus(
                                        layoutDirection = topBarLayoutDirection,
                                        start = if (showNotificationsButton) notificationsFocusRequester else if (showSearchButton) searchFocusRequester else if (showVpnButton) vpnFocusRequester else leftOfRightControlsRequester,
                                        end = resolvedSettingsRequester,
                                    )
                                },
                        )
                    }
                    val leftOfSettingsRequester = when { showProfileButton -> profileFocusRequester ?: notificationsFocusRequester ?: searchFocusRequester ?: vpnFocusRequester; showNotificationsButton -> notificationsFocusRequester ?: searchFocusRequester ?: vpnFocusRequester; showSearchButton -> searchFocusRequester ?: vpnFocusRequester; showVpnButton -> vpnFocusRequester; else -> leftOfRightControlsRequester }
                    val settingsModifier = (if (resolvedSettingsRequester != null) {
                        Modifier.focusRequester(resolvedSettingsRequester)
                    } else {
                        Modifier
                    }).semantics { testTag = "topbar_settings" }.onFocusChanged { state ->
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
                        scheme = scheme,
                        darkCinemaTopBar = darkCinemaTopBar,
                        hasAvailableUpdateBadge = hasAvailableUpdateBadge,
                        onClick = { onSelectDestination(LauncherDestination.SETTINGS) },
                        modifier = settingsModifier,
                    )
                }
            }
        }

        // Linha divisória inferior apenas nos temas Nothing Dot e Nothing Mono (conforme Definições Stitch)
        if (scheme.profile == PureGDesignProfile.NOTHING_DOT || scheme.profile == PureGDesignProfile.NOTHING_MONO) {
            val dividerColor = when {
                scheme.profile == PureGDesignProfile.NOTHING_DOT && !scheme.isDay -> Color(0xFF3F484E)
                scheme.profile == PureGDesignProfile.NOTHING_MONO && !scheme.isDay -> Color(0xFF282A2F)
                else -> scheme.outlineVariant
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(dividerColor),
            )
        }
    }
}

@Composable
private fun TopBarNavigationCluster(
    primaryTabs: List<LauncherDestination>,
    currentDestination: LauncherDestination,
    homeFocusRequester: FocusRequester,
    tabFocusRequesters: Map<LauncherDestination, FocusRequester>,
    lastPrimaryDestination: LauncherDestination?,
    dynamicIslandFocusRequester: FocusRequester,
    rightOfLeftClusterRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    hasNowPlaying: Boolean,
    topBarLayoutDirection: androidx.compose.ui.unit.LayoutDirection,
    navDebouncer: FocusSelectionDebouncer,
    scheme: PureGVisualScheme,
    darkCinemaTopBar: Boolean,
    suppressSelectedPill: Boolean,
    onSelectDestination: (LauncherDestination) -> Unit,
) {
    val isNothing = scheme.profile.isNothing
    val isGlass = scheme.profile.isGlass
    val hasOuterCapsule = isGlass || (scheme.profile.isMaterial && (scheme.isDay || darkCinemaTopBar))

    val capsuleModifier = if (hasOuterCapsule) {
        val capsuleShape = CircleShape
        val bgModifier = when (scheme.profile) {
            PureGDesignProfile.GLASS_MONOCHROME -> Modifier
                .background(
                    if (scheme.isDay) Color.White.copy(alpha = 0.45f) else scheme.onSurface.copy(alpha = 0.15f),
                    capsuleShape,
                )
                .border(
                    1.dp,
                    if (scheme.isDay) Color.White.copy(alpha = 0.75f) else scheme.onSurface.copy(alpha = 0.25f),
                    capsuleShape,
                )
            PureGDesignProfile.GLASS_CRISTAL -> Modifier
                .background(
                    if (scheme.isDay) Color.White.copy(alpha = 0.35f) else scheme.surface.copy(alpha = 0.55f),
                    capsuleShape,
                )
                .border(
                    1.dp,
                    if (scheme.isDay) Color.White.copy(alpha = 0.75f) else scheme.onSurface.copy(alpha = 0.40f),
                    capsuleShape,
                )
            PureGDesignProfile.GLASS_PRISMA -> Modifier
                .background(prismaNavBrush(scheme.isDay), capsuleShape)
                .border(
                    1.dp,
                    if (scheme.isDay) Color(0xD9FFFFFF) else Color(0x59C8E1FF),
                    capsuleShape,
                )
            else -> Modifier
                .background(
                    if (darkCinemaTopBar && !scheme.isDay) scheme.surfaceContainerLowest.copy(alpha = 0.76f) else scheme.surfaceContainerLowest.copy(alpha = 0.90f),
                    capsuleShape,
                )
                .border(
                    1.dp,
                    if (darkCinemaTopBar && !scheme.isDay) Color(0x33FFFFFF) else scheme.outlineVariant.copy(alpha = 0.60f),
                    capsuleShape,
                )
        }
        bgModifier.padding(horizontal = 6.dp, vertical = 4.dp)
    } else {
        Modifier
    }

    val renderTabsRow: @Composable () -> Unit = {
        Row(
            modifier = capsuleModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(
                when {
                    isNothing -> 10.dp
                    hasOuterCapsule -> 6.dp
                    else -> 14.dp
                },
            ),
        ) {
            primaryTabs.forEachIndexed { index, destination ->
                val requesterForTab = if (destination == LauncherDestination.HOME) {
                    homeFocusRequester
                } else {
                    tabFocusRequesters[destination]
                }
                val prevTab = primaryTabs.getOrNull(index - 1)
                val nextTab = primaryTabs.getOrNull(index + 1)
                val targetLeftRequester = when (prevTab) {
                    null -> FocusRequester.Cancel
                    LauncherDestination.HOME -> homeFocusRequester
                    else -> tabFocusRequesters[prevTab]
                }
                val targetRightRequester = when {
                    nextTab == LauncherDestination.HOME -> homeFocusRequester
                    nextTab != null -> tabFocusRequesters[nextTab]
                    destination == lastPrimaryDestination ->
                        if (hasNowPlaying) dynamicIslandFocusRequester else rightOfLeftClusterRequester
                    else -> null
                }
                val tabModifier = (if (requesterForTab != null) {
                    Modifier.focusRequester(requesterForTab)
                } else {
                    Modifier
                }).then(
                    Modifier.focusProperties {
                        if (downFocusRequester != null) {
                            down = downFocusRequester
                        }
                        applyHorizontalFocus(
                            layoutDirection = topBarLayoutDirection,
                            start = targetLeftRequester,
                            end = targetRightRequester,
                        )
                    },
                )

                TopBarNavigationTab(
                    destination = destination,
                    selected = currentDestination == destination,
                    debouncer = navDebouncer,
                    scheme = scheme,
                    inCapsule = hasOuterCapsule,
                    darkCinemaTopBar = darkCinemaTopBar,
                    suppressSelectedPill = suppressSelectedPill,
                    onClick = { onSelectDestination(destination) },
                    // Blindagem: foco de emergencia (ex.: desmontagem interna nas Definicoes)
                    // nunca deve auto-selecionar outro separador; so OK/D-pad manual navegam.
                    autoSelectEnabled = currentDestination == LauncherDestination.HOME || destination == currentDestination,
                    modifier = tabModifier,
                )
            }
        }
    }

    if (isNothing) {
        Box(
            modifier = Modifier.width(IntrinsicSize.Max),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(if (scheme.isDay) scheme.outlineVariant else Color(0xFF3F484E)),
            )
            renderTabsRow()
        }
    } else {
        renderTabsRow()
    }
}

@Composable
private fun TopBarNavigationTab(
    destination: LauncherDestination,
    selected: Boolean,
    debouncer: FocusSelectionDebouncer,
    scheme: PureGVisualScheme,
    inCapsule: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    darkCinemaTopBar: Boolean = false,
    suppressSelectedPill: Boolean = false,
    autoSelectEnabled: Boolean = true,
) {
    var isFocused by remember { mutableStateOf(false) }
    val visuallySelected = debouncer.isVisuallySelected(
        key = destination,
        isSelected = selected,
    )
    val showGradientColor = isFocused
    val isNeutralSelected = visuallySelected && !isFocused && !suppressSelectedPill
    val isNothing = scheme.profile.isNothing

    val normalBgColor = when {
        !isNothing -> Color.Transparent
        scheme.profile == PureGDesignProfile.NOTHING_DOT && !scheme.isDay -> scheme.surfaceContainerLow
        scheme.isDay && scheme.profile == PureGDesignProfile.NOTHING_MONO -> scheme.surfaceContainerLow
        scheme.isDay -> scheme.surfaceContainerLowest
        else -> scheme.surface
    }
    val normalTextColor = when {
        isNothing -> scheme.onSurfaceVariant
        darkCinemaTopBar && !inCapsule -> Color(0xE6FFFFFF)
        scheme.profile.isGlass && !scheme.isDay -> scheme.onSurface.copy(alpha = 0.85f)
        scheme.profile.isGlass && scheme.isDay -> scheme.onSurface
        inCapsule -> scheme.onSurfaceVariant
        else -> PureGTokens.WallpaperText.copy(alpha = 0.90f)
    }

    val tabShape = if (isNothing) RoundedCornerShape(8.dp) else CircleShape
    val normalBorder = if (isNothing) {
        Border(BorderStroke(1.dp, if (scheme.isDay) scheme.outlineVariant else Color(0xFF3F484E)), shape = tabShape)
    } else {
        Border.None
    }
    val selectedBorder = Border(
        border = BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder),
        shape = tabShape,
    )
    val focusedBorder = Border(
        border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
        shape = tabShape,
    )

    val textColor = when {
        showGradientColor -> scheme.itemFocusedText
        isNeutralSelected -> scheme.itemSelectedText
        else -> normalTextColor
    }

    Surface(
        selected = visuallySelected,
        onClick = { debouncer.confirmNow(onClick) },
        modifier = if (autoSelectEnabled) {
            modifier.autoSelectOnFocus(
                debouncer = debouncer,
                key = destination,
                isSelected = selected,
                onFocusStateChange = { isFocused = it },
                onSelect = onClick,
            )
        } else {
            modifier.onFocusChanged { isFocused = it.isFocused }
        },
        shape = SelectableSurfaceDefaults.shape(shape = tabShape),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = normalBgColor,
            contentColor = normalTextColor,
            selectedContainerColor = if (suppressSelectedPill) normalBgColor else scheme.itemSelectedBg,
            selectedContentColor = if (suppressSelectedPill) normalTextColor else scheme.itemSelectedText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            focusedSelectedContainerColor = scheme.itemFocusedBg,
            focusedSelectedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
            pressedSelectedContainerColor = scheme.itemFocusedBg,
            pressedSelectedContentColor = scheme.itemFocusedText,
        ),
        border = SelectableSurfaceDefaults.border(
            border = normalBorder,
            selectedBorder = if (suppressSelectedPill) normalBorder else selectedBorder,
            focusedBorder = focusedBorder,
            focusedSelectedBorder = focusedBorder,
        ),
        scale = SelectableSurfaceDefaults.scale(
            focusedScale = scheme.focusScale,
            selectedScale = 1.0f,
            focusedSelectedScale = scheme.focusScale,
        ),
    ) {
        val tabLabel = stringResource(destination.labelRes)
        val useTextShadow = !inCapsule && !isNothing && !showGradientColor && !isNeutralSelected
        Row(
            modifier = Modifier.padding(
                horizontal = if (isNothing) 12.dp else 16.dp,
                vertical = if (isNothing) 7.dp else 8.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isNothing) {
                TopBarNothingDestinationIcon(
                    destination = destination,
                    tint = textColor,
                )
            }
            Text(
                text = if (isNothing) tabLabel.uppercase() else tabLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = if (isNothing) scheme.labelFont else scheme.displayFont,
                    fontSize = if (isNothing) 12.sp else 15.sp,
                    fontWeight = if (isNeutralSelected || showGradientColor) FontWeight.SemiBold else FontWeight.Medium,
                    letterSpacing = if (isNothing) 0.5.sp else 0.sp,
                    shadow = if (useTextShadow) PureGTokens.TextShadow else Shadow.None,
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TopBarNothingDestinationIcon(
    destination: LauncherDestination,
    tint: Color,
) {
    when (destination) {
        LauncherDestination.HOME -> Icon(
            imageVector = Icons.Rounded.Home,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        LauncherDestination.WATCH_NEXT -> Icon(
            painter = painterResource(id = R.drawable.ic_play_circle),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        LauncherDestination.APPS -> Icon(
            painter = painterResource(id = R.drawable.ic_apps_grid),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        LauncherDestination.WIDGETS -> Icon(
            painter = painterResource(id = R.drawable.ic_widgets),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        LauncherDestination.SETTINGS -> Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun SettingsIconButton(
    selected: Boolean,
    debouncer: FocusSelectionDebouncer,
    scheme: PureGVisualScheme,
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
    val isNothing = scheme.profile.isNothing
    val btnShape = if (isNothing) RoundedCornerShape(8.dp) else CircleShape
    val btnSize = if (isNothing) 38.dp else 40.dp

    val normalBg = when {
        darkCinemaTopBar && !scheme.isDay -> Color(0xB80E121C)
        scheme.profile == PureGDesignProfile.GLASS_MONOCHROME ->
            if (scheme.isDay) Color.White.copy(alpha = 0.45f) else scheme.onSurface.copy(alpha = 0.15f)
        scheme.profile == PureGDesignProfile.GLASS_CRISTAL ->
            if (scheme.isDay) Color.White.copy(alpha = 0.45f) else scheme.surface.copy(alpha = 0.55f)
        scheme.profile == PureGDesignProfile.GLASS_PRISMA ->
            if (scheme.isDay) Color.White.copy(alpha = 0.65f) else scheme.surfaceContainer
        scheme.profile == PureGDesignProfile.NOTHING_DOT && !scheme.isDay -> scheme.surfaceContainerLow
        isNothing && scheme.isDay -> scheme.surfaceContainerLowest
        isNothing -> scheme.surface
        else -> scheme.surfaceContainer.copy(alpha = 0.90f)
    }
    val normalBorderColor = when {
        darkCinemaTopBar && !scheme.isDay -> Color(0x42FFFFFF)
        scheme.profile.isGlass && scheme.isDay -> Color.White.copy(alpha = 0.75f)
        scheme.profile.isGlass && !scheme.isDay -> scheme.onSurface.copy(alpha = 0.30f)
        else -> scheme.outlineVariant
    }
    val normalIconColor = if (darkCinemaTopBar && !scheme.isDay) Color(0xFFE2E2E9) else scheme.onSurface

    val iconTint = when {
        isFocused -> scheme.itemFocusedText
        visuallySelected -> scheme.settingsSelectedIcon
        else -> normalIconColor
    }

    Surface(
        selected = visuallySelected,
        onClick = { debouncer.confirmNow(onClick) },
        modifier = modifier
            .size(btnSize)
            .onFocusChanged { isFocused = it.isFocused },
        shape = SelectableSurfaceDefaults.shape(shape = btnShape),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = normalBg,
            contentColor = normalIconColor,
            selectedContainerColor = scheme.settingsSelectedBg,
            selectedContentColor = scheme.settingsSelectedIcon,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            focusedSelectedContainerColor = scheme.itemFocusedBg,
            focusedSelectedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
            pressedSelectedContainerColor = scheme.itemFocusedBg,
            pressedSelectedContentColor = scheme.itemFocusedText,
        ),
        border = SelectableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, normalBorderColor), shape = btnShape),
            selectedBorder = Border(BorderStroke(1.5.dp, scheme.settingsSelectedBorder), shape = btnShape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = btnShape),
            focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = btnShape),
        ),
        scale = SelectableSurfaceDefaults.scale(
            focusedScale = scheme.focusScale,
            selectedScale = 1.0f,
            focusedSelectedScale = scheme.focusScale,
        ),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.nav_settings),
                tint = iconTint,
                modifier = Modifier.size(21.dp),
            )
            if (hasAvailableUpdateBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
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
    scheme: PureGVisualScheme,
    modifier: Modifier = Modifier,
    darkCinemaTopBar: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isNothing = scheme.profile.isNothing
    val btnShape = if (isNothing) RoundedCornerShape(8.dp) else CircleShape
    val isLightSurface = !darkCinemaTopBar && scheme.isDay

    val focusedBgLuminance = (
        0.2126f * scheme.itemFocusedBg.red +
            0.7152f * scheme.itemFocusedBg.green +
            0.0722f * scheme.itemFocusedBg.blue
        )
    val useDarkSemantic = if (isFocused) focusedBgLuminance > 0.45f else isLightSurface

    val statusColor = when {
        isVpnActive && useDarkSemantic -> Color(0xFF15803D)
        isVpnActive -> Color(0xFF6EE7B7)
        useDarkSemantic -> Color(0xFFBA1A1A)
        else -> Color(0xFFFFB4AB)
    }

    val containerColor = when {
        darkCinemaTopBar && !scheme.isDay -> Color(0xB80E121C)
        scheme.profile == PureGDesignProfile.GLASS_MONOCHROME ->
            if (scheme.isDay) Color.White.copy(alpha = 0.45f) else scheme.onSurface.copy(alpha = 0.15f)
        scheme.profile == PureGDesignProfile.GLASS_CRISTAL ->
            if (scheme.isDay) Color.White.copy(alpha = 0.45f) else scheme.surface.copy(alpha = 0.55f)
        scheme.profile == PureGDesignProfile.GLASS_PRISMA ->
            if (scheme.isDay) Color.White.copy(alpha = 0.65f) else scheme.surfaceContainer
        scheme.profile == PureGDesignProfile.NOTHING_DOT && !scheme.isDay -> scheme.surfaceContainerLow
        isNothing && scheme.isDay -> scheme.surfaceContainerLowest
        isNothing -> scheme.surface
        !isVpnActive && scheme.profile.isMaterial -> scheme.errorContainer
        else -> scheme.surfaceContainer.copy(alpha = 0.90f)
    }
    val restingTextColor = when {
        !isVpnActive && scheme.profile.isMaterial && !darkCinemaTopBar -> scheme.onErrorContainer
        else -> statusColor
    }
    val restingBorderColor = when {
        isNothing -> if (scheme.isDay) scheme.outlineVariant else Color(0xFF3F484E)
        scheme.profile.isGlass && scheme.isDay -> Color.White.copy(alpha = 0.75f)
        scheme.profile.isGlass && !scheme.isDay -> Color.White.copy(alpha = 0.30f)
        else -> statusColor.copy(alpha = 0.45f)
    }

    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = btnShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = containerColor,
            focusedContainerColor = scheme.itemFocusedBg,
            contentColor = restingTextColor,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, restingBorderColor), shape = btnShape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = btnShape),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = scheme.focusScale,
        ),
        modifier = modifier
            .height(if (isNothing) 38.dp else 40.dp)
            .onFocusChanged { isFocused = it.isFocused },
    ) {
        val isPrismaNav = scheme.profile == PureGDesignProfile.GLASS_PRISMA && !isFocused
        Row(
            modifier = Modifier
                .then(
                    if (isPrismaNav) Modifier.background(prismaNavBrush(scheme.isDay), btnShape) else Modifier,
                )
                .padding(horizontal = if (isNothing) 12.dp else 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(statusColor, CircleShape),
            )
            Text(
                text = stringResource(R.string.top_bar_vpn_label),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = scheme.labelFont,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = if (isNothing) 0.6.sp else 0.2.sp,
                ),
                color = if (isFocused) scheme.itemFocusedText else restingTextColor,
                maxLines = 1,
            )
        }
    }
}


@Composable
private fun TopBarSearchIconButton(
    scheme: PureGVisualScheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isNothing = scheme.profile.isNothing
    val btnShape = if (isNothing) RoundedCornerShape(8.dp) else CircleShape
    val btnSize = if (isNothing) 38.dp else 40.dp
    Surface(
        onClick = onClick,
        modifier = modifier
            .size(btnSize)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = btnShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.cardSurface,
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = btnShape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = btnShape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.search_title),
                tint = if (isFocused) scheme.itemFocusedText else scheme.onSurface,
                modifier = Modifier.size(21.dp),
            )
        }
    }
}


@Composable
private fun TopBarUtilityIconButton(
    scheme: PureGVisualScheme,
    iconRes: Int,
    contentDescription: String,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isNothing = scheme.profile.isNothing
    val btnShape = if (isNothing) RoundedCornerShape(8.dp) else CircleShape
    val btnSize = if (isNothing) 38.dp else 40.dp
    Surface(
        onClick = onClick,
        modifier = modifier.size(btnSize).onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = btnShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.cardSurface,
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = btnShape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = btnShape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = if (isFocused) scheme.itemFocusedText else scheme.onSurface,
                modifier = Modifier.size(21.dp),
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 2.dp)
                        // Cápsula ≥12.sp: legível a 2–3 m para 1 e 2 dígitos.
                        .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                        .background(scheme.error, RoundedCornerShape(999.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        color = scheme.onError,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}
