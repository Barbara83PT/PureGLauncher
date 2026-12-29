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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.media.NowPlayingState
import io.pureg.launcher.ui.components.DebugBadge
import io.pureg.launcher.ui.components.DynamicMediaIsland
import io.pureg.launcher.ui.components.FocusSelectionDebouncer
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.autoSelectOnFocus
import io.pureg.launcher.ui.components.rememberFocusSelectionDebouncer
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassTopBarTabRow
import io.pureg.launcher.ui.themes.glass.GlassTopBarUtilityCluster

internal object TopBarSubpaneFocusPolicy {
    fun shouldAcceptSelection(
        isSettingsSubpaneOpen: Boolean,
        currentDestination: LauncherDestination,
        targetDestination: LauncherDestination,
    ): Boolean = !isSettingsSubpaneOpen || currentDestination == targetDestination
}

/**
 * Barra de navegação superior limpa e única (`56.dp` de altura útil, margens `48.dp` H):
 * - **PureG Material:** separadores alinhados à esquerda (Start, estilo Google TV LauncherX)
 *   sem caixa pesada à volta, com [Spacer] elástico até ao bloco utilitário à direita;
 * - **PureG Glass:** separadores centrados (pílula translúcida tvOS);
 * - **PureG Nothing:** separadores MAIÚSCULAS alinhados à esquerda com ponto cirúrgico `6.dp` na aba ativa;
 * - Regra *Quiet Until Focused* (apenas o separador ativo tem destaque tonal e o focado acende cápsula/borda);
 * - Botões utilitários uniformes (`40.dp`) à direita (Ilha Dinâmica, VPN discreta no flavor `github`,
 *   Notificações e Definições) com suporte RTL completo.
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
    onOpenNowPlayingApp: () -> Boolean = { true },
    showNotificationsButton: Boolean = true,
    onNotificationsClick: () -> Unit = {},
    notificationsFocusRequester: FocusRequester? = null,
    notificationsBadgeCount: Int = 0,
    showVpnButton: Boolean = true,
    isVpnActive: Boolean = false,
    onVpnClick: () -> Unit = {},
    isWatchNextEdgeToEdge: Boolean = false,
    hasAvailableUpdateBadge: Boolean = false,
    isSettingsSubpaneOpen: Boolean = false,
) {
    val scheme = LocalPureGVisualScheme.current
    val darkCinemaTopBar = isWatchNextEdgeToEdge && !scheme.isDay
    val primaryTabs = LauncherDestination.primaryTabs
    val fallbackHomeFocusRequester = remember { FocusRequester() }
    val homeFocusRequester = tabFocusRequesters[LauncherDestination.HOME] ?: fallbackHomeFocusRequester
    val dynamicIslandFocusRequester = remember { FocusRequester() }
    var initialFocusRequested by remember { mutableStateOf(false) }
    // Abas: seleção imediata ao focar (sem atraso de debounce).
    val navDebouncer = rememberFocusSelectionDebouncer(debounceMillis = 0L)
    val safeSelectDestination: (LauncherDestination) -> Unit = { destination ->
        if (
            TopBarSubpaneFocusPolicy.shouldAcceptSelection(
                isSettingsSubpaneOpen = isSettingsSubpaneOpen,
                currentDestination = currentDestination,
                targetDestination = destination,
            )
        ) {
            onSelectDestination(destination)
        }
    }

    LaunchedEffect(Unit) {
        if (!initialFocusRequested && !isSettingsSubpaneOpen) {
            initialFocusRequested = true
            withFrameNanos { }
            val targetRequester = tabFocusRequesters[currentDestination] ?: homeFocusRequester
            runCatching { targetRequester.requestFocus() }
        }
    }

    val scrimModifier = if (darkCinemaTopBar && scheme.hudScrimTop != Color.Transparent) {
        val topScrimColor = scheme.hudScrimTop
        Modifier.drawWithCache {
            val brush = Brush.verticalGradient(colors = listOf(topScrimColor, Color.Transparent))
            onDrawBehind {
                drawRect(brush = brush)
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(scrimModifier)
            .padding(start = 48.dp, end = 48.dp, top = 26.dp, bottom = 8.dp),
    ) {
        val resolvedSettingsRequester = settingsIconFocusRequester ?: tabFocusRequesters[LauncherDestination.SETTINGS]
        val vpnFocusRequester = remember { FocusRequester() }
        val resolvedNotificationsRequester = notificationsFocusRequester ?: remember { FocusRequester() }
        val rightOfLeftClusterRequester = when {
            showVpnButton -> vpnFocusRequester
            showNotificationsButton -> resolvedNotificationsRequester
            else -> resolvedSettingsRequester
        }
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

        if (scheme.profile.isMaterial) {
            // Material (estilo Google TV LauncherX): separadores à esquerda (Start, safe area 48.dp) + Spacer elástico até aos utilitários à direita.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                    isSettingsSubpaneOpen = isSettingsSubpaneOpen,
                    onSelectDestination = safeSelectDestination,
                )

                Spacer(modifier = Modifier.weight(1f))

                TopBarUtilityCluster(
                    includeDebugBadge = true,
                    nowPlaying = nowPlaying,
                    onMediaPlayPause = onMediaPlayPause,
                    onMediaSkipPrevious = onMediaSkipPrevious,
                    onMediaSkipNext = onMediaSkipNext,
                    onOpenNowPlayingApp = onOpenNowPlayingApp,
                    dynamicIslandFocusRequester = dynamicIslandFocusRequester,
                    lastPrimaryTabRequester = lastPrimaryTabRequester,
                    rightOfLeftClusterRequester = rightOfLeftClusterRequester,
                    downFocusRequester = downFocusRequester,
                    settingsDownFocusRequester = settingsDownFocusRequester,
                    topBarLayoutDirection = topBarLayoutDirection,
                    navDebouncer = navDebouncer,
                    showVpnButton = showVpnButton,
                    isVpnActive = isVpnActive,
                    onVpnClick = { if (!isSettingsSubpaneOpen) onVpnClick() },
                    vpnFocusRequester = vpnFocusRequester,
                    showNotificationsButton = showNotificationsButton,
                    notificationsBadgeCount = notificationsBadgeCount,
                    onNotificationsClick = { if (!isSettingsSubpaneOpen) onNotificationsClick() },
                    notificationsFocusRequester = resolvedNotificationsRequester,
                    currentDestination = currentDestination,
                    resolvedSettingsRequester = resolvedSettingsRequester,
                    leftOfRightControlsRequester = leftOfRightControlsRequester,
                    scheme = scheme,
                    darkCinemaTopBar = darkCinemaTopBar,
                    hasAvailableUpdateBadge = hasAvailableUpdateBadge,
                    isSettingsSubpaneOpen = isSettingsSubpaneOpen,
                    onSelectDestination = safeSelectDestination,
                )
            }
        } else if (scheme.profile.isNothing) {
            // Nothing (Dot-Matrix): abas MAIÚSCULAS alinhadas à esquerda + utilitários à direita (guia Stitch).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                    isSettingsSubpaneOpen = isSettingsSubpaneOpen,
                    onSelectDestination = safeSelectDestination,
                )

                Spacer(modifier = Modifier.weight(1f))

                TopBarUtilityCluster(
                    includeDebugBadge = false,
                    nowPlaying = nowPlaying,
                    onMediaPlayPause = onMediaPlayPause,
                    onMediaSkipPrevious = onMediaSkipPrevious,
                    onMediaSkipNext = onMediaSkipNext,
                    onOpenNowPlayingApp = onOpenNowPlayingApp,
                    dynamicIslandFocusRequester = dynamicIslandFocusRequester,
                    lastPrimaryTabRequester = lastPrimaryTabRequester,
                    rightOfLeftClusterRequester = rightOfLeftClusterRequester,
                    downFocusRequester = downFocusRequester,
                    settingsDownFocusRequester = settingsDownFocusRequester,
                    topBarLayoutDirection = topBarLayoutDirection,
                    navDebouncer = navDebouncer,
                    showVpnButton = showVpnButton,
                    isVpnActive = isVpnActive,
                    onVpnClick = { if (!isSettingsSubpaneOpen) onVpnClick() },
                    vpnFocusRequester = vpnFocusRequester,
                    showNotificationsButton = showNotificationsButton,
                    notificationsBadgeCount = notificationsBadgeCount,
                    onNotificationsClick = { if (!isSettingsSubpaneOpen) onNotificationsClick() },
                    notificationsFocusRequester = resolvedNotificationsRequester,
                    currentDestination = currentDestination,
                    resolvedSettingsRequester = resolvedSettingsRequester,
                    leftOfRightControlsRequester = leftOfRightControlsRequester,
                    scheme = scheme,
                    darkCinemaTopBar = darkCinemaTopBar,
                    hasAvailableUpdateBadge = hasAvailableUpdateBadge,
                    isSettingsSubpaneOpen = isSettingsSubpaneOpen,
                    onSelectDestination = safeSelectDestination,
                )
            }
        } else {
            // Glass: layout de 3 slots centrando as abas matematicamente sem deslocar com a Ilha Dinâmica.
            Layout(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                content = {
                    // Slot 0 (Esquerda): apenas selo DEBUG discreto (vazio em release)
                    Box(contentAlignment = Alignment.CenterStart) {
                        DebugBadge()
                    }

                    // Slot 1 (Centro): Separadores principais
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
                        isSettingsSubpaneOpen = isSettingsSubpaneOpen,
                        onSelectDestination = safeSelectDestination,
                    )

                    // Slot 2 (Direita): Ilha Dinâmica (largura reservada fixa) + botões 40.dp uniformes
                    TopBarUtilityCluster(
                        includeDebugBadge = false,
                        nowPlaying = nowPlaying,
                        onMediaPlayPause = onMediaPlayPause,
                        onMediaSkipPrevious = onMediaSkipPrevious,
                        onMediaSkipNext = onMediaSkipNext,
                        onOpenNowPlayingApp = onOpenNowPlayingApp,
                        dynamicIslandFocusRequester = dynamicIslandFocusRequester,
                        lastPrimaryTabRequester = lastPrimaryTabRequester,
                        rightOfLeftClusterRequester = rightOfLeftClusterRequester,
                        downFocusRequester = downFocusRequester,
                        settingsDownFocusRequester = settingsDownFocusRequester,
                        topBarLayoutDirection = topBarLayoutDirection,
                        navDebouncer = navDebouncer,
                        showVpnButton = showVpnButton,
                        isVpnActive = isVpnActive,
                        onVpnClick = { if (!isSettingsSubpaneOpen) onVpnClick() },
                        vpnFocusRequester = vpnFocusRequester,
                        showNotificationsButton = showNotificationsButton,
                        notificationsBadgeCount = notificationsBadgeCount,
                        onNotificationsClick = { if (!isSettingsSubpaneOpen) onNotificationsClick() },
                        notificationsFocusRequester = resolvedNotificationsRequester,
                        currentDestination = currentDestination,
                        resolvedSettingsRequester = resolvedSettingsRequester,
                        leftOfRightControlsRequester = leftOfRightControlsRequester,
                        scheme = scheme,
                        darkCinemaTopBar = darkCinemaTopBar,
                        hasAvailableUpdateBadge = hasAvailableUpdateBadge,
                        isSettingsSubpaneOpen = isSettingsSubpaneOpen,
                        onSelectDestination = safeSelectDestination,
                    )
                },
            ) { measurables, constraints ->
                val maxW = constraints.maxWidth
                val barH = constraints.maxHeight
                val looseConstraints = Constraints(minWidth = 0, maxWidth = maxW, minHeight = 0, maxHeight = barH)

                val leftPlaceable = measurables[0].measure(looseConstraints)
                val rightPlaceable = measurables[2].measure(looseConstraints)
                val gapPx = 16.dp.roundToPx()
                val availableForTabs = (maxW - rightPlaceable.width - gapPx).coerceAtLeast(0)
                val centerPlaceable = measurables[1].measure(
                    Constraints(minWidth = 0, maxWidth = availableForTabs, minHeight = 0, maxHeight = barH),
                )

                layout(maxW, barH) {
                    val idealCenterX = (maxW - centerPlaceable.width) / 2
                    val maxCenterX = (maxW - rightPlaceable.width - gapPx - centerPlaceable.width)
                        .coerceAtLeast(0)
                    val minCenterX = if (leftPlaceable.width > 0) leftPlaceable.width + gapPx else 0
                    val placedCenterX = idealCenterX
                        .coerceAtMost(maxCenterX)
                        .coerceAtLeast(minCenterX.coerceAtMost(maxCenterX))

                    if (leftPlaceable.width > 0 && leftPlaceable.width + 8.dp.roundToPx() <= placedCenterX) {
                        leftPlaceable.placeRelative(0, (barH - leftPlaceable.height) / 2)
                    }
                    centerPlaceable.placeRelative(placedCenterX, (barH - centerPlaceable.height) / 2)
                    rightPlaceable.placeRelative(maxW - rightPlaceable.width, (barH - rightPlaceable.height) / 2)
                }
            }
        }
    }
}

@Composable
private fun TopBarUtilityCluster(
    includeDebugBadge: Boolean,
    nowPlaying: NowPlayingState?,
    onMediaPlayPause: () -> Unit,
    onMediaSkipPrevious: () -> Unit,
    onMediaSkipNext: () -> Unit,
    onOpenNowPlayingApp: () -> Boolean,
    dynamicIslandFocusRequester: FocusRequester,
    lastPrimaryTabRequester: FocusRequester?,
    rightOfLeftClusterRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    settingsDownFocusRequester: FocusRequester?,
    topBarLayoutDirection: androidx.compose.ui.unit.LayoutDirection,
    navDebouncer: FocusSelectionDebouncer,
    showVpnButton: Boolean,
    isVpnActive: Boolean,
    onVpnClick: () -> Unit,
    vpnFocusRequester: FocusRequester,
    showNotificationsButton: Boolean,
    notificationsBadgeCount: Int,
    onNotificationsClick: () -> Unit,
    notificationsFocusRequester: FocusRequester?,
    currentDestination: LauncherDestination,
    resolvedSettingsRequester: FocusRequester?,
    leftOfRightControlsRequester: FocusRequester?,
    scheme: PureGVisualScheme,
    darkCinemaTopBar: Boolean,
    hasAvailableUpdateBadge: Boolean,
    isSettingsSubpaneOpen: Boolean = false,
    onSelectDestination: (LauncherDestination) -> Unit,
) {
    val isGlass = scheme.profile.isGlass
    val leftOfSettingsRequester = when {
        showNotificationsButton && notificationsFocusRequester != null -> notificationsFocusRequester
        showVpnButton -> vpnFocusRequester
        else -> leftOfRightControlsRequester
    }
    // Lote 1 — Glass (Apple tvOS): bolhas utilitárias flutuantes `44.dp` dedicadas
    // (`ui/themes/glass`), mantendo exatamente o mesmo encaminhamento de foco.
    if (isGlass) {
        val glassVpnModifier = Modifier
            .focusRequester(vpnFocusRequester)
            .onFocusChanged { state ->
                navDebouncer.notifyManualItemFocus(
                    key = "topbar_vpn",
                    isFocused = state.isFocused,
                )
            }
            .focusProperties {
                canFocus = !isSettingsSubpaneOpen
                if (settingsDownFocusRequester != null) {
                    down = settingsDownFocusRequester
                }
                applyHorizontalFocus(
                    layoutDirection = topBarLayoutDirection,
                    start = leftOfRightControlsRequester,
                    end = if (showNotificationsButton) notificationsFocusRequester else resolvedSettingsRequester,
                )
            }
        val glassNotificationsModifier = (if (notificationsFocusRequester != null) {
            Modifier.focusRequester(notificationsFocusRequester)
        } else {
            Modifier
        }).onFocusChanged { state ->
            navDebouncer.notifyManualItemFocus(
                key = "topbar_notifications",
                isFocused = state.isFocused,
            )
        }.focusProperties {
            canFocus = !isSettingsSubpaneOpen
            if (settingsDownFocusRequester != null) down = settingsDownFocusRequester
            applyHorizontalFocus(
                layoutDirection = topBarLayoutDirection,
                start = if (showVpnButton) vpnFocusRequester else leftOfRightControlsRequester,
                end = resolvedSettingsRequester,
            )
        }
        val glassSettingsModifier = (if (resolvedSettingsRequester != null) {
            Modifier.focusRequester(resolvedSettingsRequester)
        } else {
            Modifier
        }).onFocusChanged { state ->
            navDebouncer.notifyManualItemFocus(
                key = LauncherDestination.SETTINGS,
                isFocused = state.isFocused,
            )
        }.focusProperties {
            canFocus = !isSettingsSubpaneOpen
            if (settingsDownFocusRequester != null) {
                down = settingsDownFocusRequester
            }
            applyHorizontalFocus(
                layoutDirection = topBarLayoutDirection,
                start = leftOfSettingsRequester,
                end = FocusRequester.Cancel,
            )
        }
        GlassTopBarUtilityCluster(
            nowPlaying = nowPlaying,
            onMediaPlayPause = onMediaPlayPause,
            onMediaSkipPrevious = onMediaSkipPrevious,
            onMediaSkipNext = onMediaSkipNext,
            onOpenNowPlayingApp = onOpenNowPlayingApp,
            dynamicIslandFocusRequester = dynamicIslandFocusRequester,
            lastPrimaryTabRequester = lastPrimaryTabRequester,
            rightOfLeftClusterRequester = rightOfLeftClusterRequester,
            downFocusRequester = downFocusRequester,
            showVpnButton = showVpnButton,
            isVpnActive = isVpnActive,
            onVpnClick = onVpnClick,
            vpnModifier = glassVpnModifier,
            showNotificationsButton = showNotificationsButton,
            notificationsBadgeCount = notificationsBadgeCount,
            onNotificationsClick = onNotificationsClick,
            notificationsModifier = glassNotificationsModifier,
            isSettingsSelected = currentDestination == LauncherDestination.SETTINGS,
            hasAvailableUpdateBadge = hasAvailableUpdateBadge,
            isSettingsSubpaneOpen = isSettingsSubpaneOpen,
            onSettingsClick = { onSelectDestination(LauncherDestination.SETTINGS) },
            settingsModifier = glassSettingsModifier,
        )
        return
    }

    Row(
        modifier = Modifier.zIndex(5f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) {
        if (includeDebugBadge) {
            DebugBadge()
        }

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
                modifier = Modifier.focusProperties { canFocus = !isSettingsSubpaneOpen },
                leftFocusRequester = lastPrimaryTabRequester,
                rightFocusRequester = rightOfLeftClusterRequester,
                downFocusRequester = downFocusRequester,
            )
        }

        TopBarNetworkStatusIcon(darkCinemaTopBar = darkCinemaTopBar)

        if (showVpnButton) {
            TopBarVpnIconButton(
                isVpnActive = isVpnActive,
                onClick = onVpnClick,
                scheme = scheme,
                darkCinemaTopBar = darkCinemaTopBar,
                modifier = Modifier
                    .focusRequester(vpnFocusRequester)
                    .onFocusChanged { state ->
                        navDebouncer.notifyManualItemFocus(
                            key = "topbar_vpn",
                            isFocused = state.isFocused,
                        )
                    }
                    .focusProperties {
                        canFocus = !isSettingsSubpaneOpen
                        if (settingsDownFocusRequester != null) {
                            down = settingsDownFocusRequester
                        }
                        applyHorizontalFocus(
                            layoutDirection = topBarLayoutDirection,
                            start = leftOfRightControlsRequester,
                            end = if (showNotificationsButton) notificationsFocusRequester else resolvedSettingsRequester,
                        )
                    },
            )
        }

        if (showNotificationsButton) {
            TopBarUtilityIconButton(
                scheme = scheme,
                darkCinemaTopBar = darkCinemaTopBar,
                iconRes = R.drawable.ic_play_store,
                contentDescription = stringResource(R.string.apps_tab_play_store),
                badgeCount = notificationsBadgeCount,
                onClick = onNotificationsClick,
                modifier = Modifier
                    .semantics { testTag = "topbar_notifications" }
                    .then(if (notificationsFocusRequester != null) Modifier.focusRequester(notificationsFocusRequester) else Modifier)
                    .onFocusChanged { state ->
                        navDebouncer.notifyManualItemFocus(
                            key = "topbar_notifications",
                            isFocused = state.isFocused,
                        )
                    }
                    .focusProperties {
                        canFocus = !isSettingsSubpaneOpen
                        if (settingsDownFocusRequester != null) down = settingsDownFocusRequester
                        applyHorizontalFocus(
                            layoutDirection = topBarLayoutDirection,
                            start = if (showVpnButton) vpnFocusRequester else leftOfRightControlsRequester,
                            end = resolvedSettingsRequester,
                        )
                    },
            )
        }

        val settingsModifier = (if (resolvedSettingsRequester != null) {
            Modifier.focusRequester(resolvedSettingsRequester)
        } else {
            Modifier
        }).semantics { testTag = "topbar_settings" }.onFocusChanged { state ->
            navDebouncer.notifyManualItemFocus(
                key = LauncherDestination.SETTINGS,
                isFocused = state.isFocused,
            )
        }.focusProperties {
            canFocus = !isSettingsSubpaneOpen
            if (settingsDownFocusRequester != null) {
                down = settingsDownFocusRequester
            }
            applyHorizontalFocus(
                layoutDirection = topBarLayoutDirection,
                start = leftOfSettingsRequester,
                end = FocusRequester.Cancel,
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
    isSettingsSubpaneOpen: Boolean = false,
    onSelectDestination: (LauncherDestination) -> Unit,
) {
    val isNothing = scheme.profile.isNothing
    val isGlass = scheme.profile.isGlass
    // Lote 1 — Glass (Apple tvOS): pílula flutuante centrada dedicada em `ui/themes/glass`
    // com *White Focus Pill*; Material (LauncherX) e Nothing mantêm o layout original.
    if (isGlass) {
        GlassTopBarTabRow(
            primaryTabs = primaryTabs,
            currentDestination = currentDestination,
            onSelectDestination = onSelectDestination,
            homeFocusRequester = homeFocusRequester,
            tabFocusRequesters = tabFocusRequesters,
            lastPrimaryDestination = lastPrimaryDestination,
            dynamicIslandFocusRequester = dynamicIslandFocusRequester,
            rightOfLeftClusterRequester = rightOfLeftClusterRequester,
            downFocusRequester = downFocusRequester,
            hasNowPlaying = hasNowPlaying,
            layoutDirection = topBarLayoutDirection,
            navDebouncer = navDebouncer,
            isSettingsSubpaneOpen = isSettingsSubpaneOpen,
            autoSelectEnabled = !isSettingsSubpaneOpen,
        )
        return
    }
    // No Modo Dia, envolve os separadores numa cápsula translúcida limpa (tokens do tema)
    // para manter alto contraste mesmo sobre céu dinâmico escuro (fim de tarde/noite).
    val hasOuterCapsule = scheme.isDay
    val capsuleShape = if (isNothing) RoundedCornerShape(scheme.chipRadius) else CircleShape
    val rowModifier = if (hasOuterCapsule) {
        Modifier
            .background(scheme.topBarFloatingBackground, capsuleShape)
            .border(BorderStroke(1.dp, scheme.hudBorder), capsuleShape)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    } else {
        Modifier
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                    canFocus = !isSettingsSubpaneOpen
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
                autoSelectEnabled = !isSettingsSubpaneOpen,
                modifier = tabModifier,
            )
        }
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
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    val normalBgColor = Color.Transparent
    val normalTextColor = when {
        inCapsule -> scheme.onSurface.copy(alpha = 0.80f)
        isNothing && !scheme.isDay -> scheme.wallpaperText.copy(alpha = 0.86f)
        isNothing -> scheme.onSurfaceVariant
        darkCinemaTopBar -> scheme.wallpaperText.copy(alpha = 0.90f)
        scheme.profile.isMaterial && scheme.isDay -> scheme.onSurface.copy(alpha = 0.80f)
        scheme.profile.isMaterial -> scheme.wallpaperText.copy(alpha = 0.66f)
        else -> scheme.wallpaperText.copy(alpha = 0.88f)
    }

    val tabShape = if (isNothing) RoundedCornerShape(scheme.chipRadius) else CircleShape
    val normalBorder = Border.None
    val selectedBg = when {
        inCapsule && isNothing -> scheme.surfaceContainerHighest.copy(alpha = 0.72f)
        inCapsule -> scheme.surfaceContainerHighest.copy(alpha = 0.80f)
        isNothing -> Color.Transparent
        scheme.profile.isMaterial -> Color.Transparent
        else -> scheme.surfaceContainerHighest.copy(alpha = if (scheme.isDay) 0.92f else 0.88f)
    }
    val selectedText = when {
        isNothing -> scheme.onSurface
        scheme.profile.isMaterial -> scheme.onSurface
        else -> scheme.onSurface
    }
    val selectedBorder = Border.None
    val focusedBorder = Border(
        border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
        shape = tabShape,
    )

    val textColor = when {
        showGradientColor -> scheme.itemFocusedText
        isNeutralSelected -> selectedText
        else -> normalTextColor
    }

    Box(
        contentAlignment = Alignment.Center,
    ) {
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
                selectedContainerColor = if (suppressSelectedPill) normalBgColor else selectedBg,
                selectedContentColor = if (suppressSelectedPill) normalTextColor else selectedText,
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
                focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
                selectedScale = 1.0f,
                focusedSelectedScale = if (ultraLight) 1.0f else scheme.focusScale,
            ),
        ) {
            val tabLabel = stringResource(destination.labelRes)
            val textShadow = when {
                inCapsule || showGradientColor || isNeutralSelected -> Shadow.None
                scheme.profile.isMaterial && scheme.isDay && !darkCinemaTopBar -> Shadow(
                    color = scheme.surface.copy(alpha = 0.72f),
                    offset = Offset(0f, 1f),
                    blurRadius = 6f,
                )
                !scheme.isDay -> scheme.wallpaperTextShadow
                else -> Shadow.None
            }
            Column(
                modifier = Modifier.padding(
                    horizontal = if (isNothing) 14.dp else 18.dp,
                    vertical = if (isNothing) 7.dp else 8.dp,
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (isNothing) tabLabel.uppercase() else tabLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = if (isNothing) scheme.headlineFont else scheme.displayFont,
                        fontSize = if (isNothing) 14.sp else 15.sp,
                        fontWeight = if (isNeutralSelected || showGradientColor) FontWeight.SemiBold else FontWeight.Medium,
                        letterSpacing = if (isNothing) 0.8.sp else 0.sp,
                        shadow = textShadow,
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isNothing) {
                    // Reserva sempre o espaço do ponto cirúrgico 6.dp para não deslocar o texto ao trocar de aba.
                    Box(
                        modifier = Modifier
                            .padding(top = 3.dp)
                            .size(6.dp)
                            .then(
                                if (visuallySelected) {
                                    Modifier.background(scheme.activeAccent, CircleShape)
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun resolveUtilityContainerColor(
    scheme: PureGVisualScheme,
    darkCinemaTopBar: Boolean,
): Color = when {
    darkCinemaTopBar && !scheme.isDay -> scheme.topBarFloatingBackground
    scheme.profile.isGlass -> scheme.topBarFloatingBackground
    scheme.profile.isNothing -> scheme.surfaceContainer.copy(alpha = 0.90f)
    else -> scheme.surfaceContainerLow.copy(alpha = 0.82f)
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
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val btnShape = if (isNothing) RoundedCornerShape(scheme.chipRadius) else CircleShape
    val normalBg = resolveUtilityContainerColor(scheme, darkCinemaTopBar)
    val normalIconColor = if (darkCinemaTopBar && !scheme.isDay) scheme.wallpaperTextMuted else scheme.onSurface
    val iconTint = when {
        isFocused -> scheme.itemFocusedText
        visuallySelected -> scheme.settingsSelectedIcon
        else -> normalIconColor
    }

    Surface(
        selected = visuallySelected,
        onClick = { debouncer.confirmNow(onClick) },
        modifier = modifier
            .size(40.dp)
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
            border = Border.None,
            selectedBorder = Border(BorderStroke(1.5.dp, scheme.settingsSelectedBorder), shape = btnShape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = btnShape),
            focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = btnShape),
        ),
        scale = SelectableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
            selectedScale = 1.0f,
            focusedSelectedScale = if (ultraLight) 1.0f else scheme.focusScale,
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
                modifier = Modifier.size(20.dp),
            )
            if (hasAvailableUpdateBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 6.dp)
                        .size(8.dp)
                        .background(if (scheme.profile.isNothing) scheme.accent else scheme.success, CircleShape)
                        .border(1.dp, scheme.surfaceContainerLowest, CircleShape),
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
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val btnShape = if (isNothing) RoundedCornerShape(scheme.chipRadius) else CircleShape
    val statusDotColor = when {
        isNothing && isVpnActive -> scheme.onSurface
        isNothing -> scheme.accent
        isVpnActive -> scheme.success
        else -> scheme.error
    }
    val normalBg = resolveUtilityContainerColor(scheme, darkCinemaTopBar)
    val normalIconColor = if (darkCinemaTopBar && !scheme.isDay) scheme.wallpaperTextMuted else scheme.onSurface
    val iconTint = if (isFocused) scheme.itemFocusedText else normalIconColor

    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = btnShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = normalBg,
            focusedContainerColor = scheme.itemFocusedBg,
            contentColor = normalIconColor,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = btnShape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale),
        modifier = modifier
            .size(40.dp)
            .onFocusChanged { isFocused = it.isFocused },
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_dns),
                contentDescription = stringResource(R.string.top_bar_vpn_label),
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
            // Ponto discreto de estado (verde ativo / vermelho inativo) sem cápsula berrante
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(8.dp)
                    .background(statusDotColor, CircleShape)
                    .border(1.dp, scheme.surfaceContainerLowest, CircleShape),
            )
        }
    }
}

@Composable
private fun TopBarUtilityIconButton(
    scheme: PureGVisualScheme,
    darkCinemaTopBar: Boolean,
    iconRes: Int,
    contentDescription: String,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isNothing = scheme.profile.isNothing
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val btnShape = if (isNothing) RoundedCornerShape(scheme.chipRadius) else CircleShape
    val normalBg = resolveUtilityContainerColor(scheme, darkCinemaTopBar)
    val normalIconColor = if (darkCinemaTopBar && !scheme.isDay) scheme.wallpaperTextMuted else scheme.onSurface

    Surface(
        onClick = onClick,
        modifier = modifier
            .size(40.dp)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = btnShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = normalBg,
            contentColor = normalIconColor,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = btnShape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = if (isFocused) scheme.itemFocusedText else normalIconColor,
                modifier = Modifier.size(20.dp),
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 2.dp)
                        // Cápsula ≥12.sp: legível a 2–3 m para 1 e 2 dígitos (alinhada ao Stitch).
                        .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                        .background(
                            scheme.notificationBadgeBg,
                            RoundedCornerShape(if (scheme.profile.isNothing) 4.dp else 999.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = scheme.notificationBadgeFg,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}
