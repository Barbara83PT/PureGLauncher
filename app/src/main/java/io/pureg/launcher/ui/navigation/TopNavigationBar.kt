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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import io.pureg.launcher.ui.themes.glass.glassTvOsSurface
import io.pureg.launcher.ui.themes.glass.rememberGlassTvOsTokens

internal object TopBarSubpaneFocusPolicy {
    fun shouldAcceptSelection(
        isSettingsSubpaneOpen: Boolean,
        currentDestination: LauncherDestination,
        targetDestination: LauncherDestination,
    ): Boolean = !isSettingsSubpaneOpen || currentDestination == targetDestination
}

/**
 * Barra de navegação superior limpa e única (`56.dp` de altura útil, margens `48.dp` H):
 * - **PureG Material (`ideia1 · Cápsula Tonal Contínua`):** duas cápsulas tonais contínuas (`999.dp`,
 *   altura `52.dp`, padding interno `4.dp`, fundo `surfaceContainerLow` ~88% sem bordas `1.dp`),
 *   pílula ativa/focada sólida `primary` à esquerda e cluster único de utilitários à direita;
 * - **PureG Glass (`ideia1 · Cápsula Única tvOS`):** pílula única translúcida centrada com
 *   separadores, Ilha Dinâmica e atalhos;
 * - **PureG Nothing (`ideia2 · Full-Width + Telemetria`):** estrutura full-width com hairline
 *   inferior `1.dp`, separadores MAIÚSCULAS com bloco sólido invertido + ponto `#D71921` no ativo,
 *   bloco de telemetria mono real (`WI-FI`/`ETH`/`OFF`, `VPN`, `UPD`, `CFG`) e utilitários em blocos `8.dp` com borda `1.dp`.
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
    onBackKey: (() -> Boolean)? = null,
    onMediaIslandExpandedChanged: (Boolean) -> Unit = {},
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
            // Material (ideia1), Glass (ideia1) e Nothing (ideia2): foco inicial direto na 1.ª app favorita no Início.
            if ((scheme.profile.isMaterial || scheme.profile.isGlass || scheme.profile.isNothing) && currentDestination == LauncherDestination.HOME) {
                return@LaunchedEffect
            }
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

    var consumedTopBarBackDown by remember { mutableStateOf(false) }
    val topBarBackPreviewModifier = if (onBackKey != null) {
        Modifier.onPreviewKeyEvent { keyEvent ->
            val isBackKey = keyEvent.key == androidx.compose.ui.input.key.Key.Back ||
                keyEvent.key == androidx.compose.ui.input.key.Key.Escape ||
                keyEvent.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_BACK
            if (!isBackKey) return@onPreviewKeyEvent false
            when (keyEvent.type) {
                androidx.compose.ui.input.key.KeyEventType.KeyDown -> {
                    if (keyEvent.nativeKeyEvent.repeatCount == 0) {
                        consumedTopBarBackDown = onBackKey()
                    }
                    consumedTopBarBackDown
                }
                androidx.compose.ui.input.key.KeyEventType.KeyUp -> {
                    val wasConsumed = consumedTopBarBackDown
                    consumedTopBarBackDown = false
                    wasConsumed
                }
                else -> false
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(scrimModifier)
            .then(topBarBackPreviewModifier)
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
            // Material (ideia1 · Cápsula Tonal Contínua): duas cápsulas tonais contínuas (52.dp, radius 999.dp,
            // surfaceContainerLow@88%, sem bordas 1.dp) com Spacer elástico entre abas e utilitários.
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
                    onMediaIslandExpandedChanged = onMediaIslandExpandedChanged,
                )
            }
        } else if (scheme.profile.isNothing) {
            // Nothing (ideia2 · Full-Width + Telemetria): barra de ponta a ponta na safe area (48.dp H)
            // com hairline inferior contínua de 1.dp, telemetria mono real e blocos técnicos 8.dp.
            val hairlineColor = scheme.onSurface.copy(alpha = 0.28f)
            Column(
                modifier = Modifier.fillMaxWidth(),
            ) {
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
                        onMediaIslandExpandedChanged = onMediaIslandExpandedChanged,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(hairlineColor),
                )
            }
        } else {
            // Glass (ideia1 · Cápsula Única tvOS): une abas, Ilha Dinâmica e atalhos numa única barra
            // de vidro centrada (999.dp, padding 6×10.dp) com brilho especular e divisória 1.dp.
            val glassTokens = rememberGlassTvOsTokens()
            val ultraLight = LocalPerformanceProfile.current.ultraLightActive
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    modifier = Modifier
                        .glassTvOsSurface(
                            tokens = glassTokens,
                            cornerRadius = 999.dp,
                            ultraLight = ultraLight,
                            baseColor = glassTokens.pillBg,
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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

                    Box(
                        modifier = Modifier
                            .size(width = 1.dp, height = 24.dp)
                            .background(glassTokens.specular.copy(alpha = if (glassTokens.isDay) 0.7f else 0.45f)),
                    )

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
                        onMediaIslandExpandedChanged = onMediaIslandExpandedChanged,
                    )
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
    onMediaIslandExpandedChanged: (Boolean) -> Unit = {},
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
            onMediaIslandExpandedChanged = onMediaIslandExpandedChanged,
        )
        return
    }

    val isMaterial = scheme.profile.isMaterial
    val isNothing = scheme.profile.isNothing
    val materialCapsuleBg = scheme.surfaceContainerLow.copy(alpha = 0.88f)
    val utilityIconsContent: @Composable () -> Unit = {
        if (!isNothing) {
            TopBarNetworkStatusIcon(
                darkCinemaTopBar = darkCinemaTopBar,
                inCluster = isMaterial,
            )
        }

        if (showVpnButton) {
            TopBarVpnIconButton(
                isVpnActive = isVpnActive,
                onClick = onVpnClick,
                scheme = scheme,
                darkCinemaTopBar = darkCinemaTopBar,
                inCluster = isMaterial,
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
                inCluster = isMaterial,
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
            inCluster = isMaterial,
            hasAvailableUpdateBadge = hasAvailableUpdateBadge,
            onClick = { onSelectDestination(LauncherDestination.SETTINGS) },
            modifier = settingsModifier,
        )
    }

    Row(
        modifier = Modifier.zIndex(5f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isNothing) 8.dp else 10.dp, Alignment.End),
    ) {
        if (includeDebugBadge) {
            DebugBadge()
        }

        if (isNothing) {
            NothingTopBarTelemetryBlock(
                scheme = scheme,
                showVpnActive = showVpnButton && isVpnActive,
                hasAvailableUpdateBadge = hasAvailableUpdateBadge,
                isSettingsSelected = currentDestination == LauncherDestination.SETTINGS,
                compact = nowPlaying != null,
            )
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
                onExpandedChanged = onMediaIslandExpandedChanged,
            )
        }

        if (isMaterial) {
            // Cluster único tonal contínuo (999.dp, altura 52.dp, padding 4.dp, sem bordas 1.dp).
            Row(
                modifier = Modifier
                    .height(52.dp)
                    .background(materialCapsuleBg, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                utilityIconsContent()
            }
        } else {
            utilityIconsContent()
        }
    }
}

@Composable
private fun NothingTopBarTelemetryBlock(
    scheme: PureGVisualScheme,
    showVpnActive: Boolean,
    hasAvailableUpdateBadge: Boolean,
    isSettingsSelected: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val netState = rememberTopBarNetworkState()
    val netLabel = when (netState) {
        TopBarNetworkState.WIFI -> "WI-FI"
        TopBarNetworkState.ETHERNET -> "ETH"
        TopBarNetworkState.OFFLINE -> "OFF"
    }
    val dotColor = if (netState == TopBarNetworkState.OFFLINE) scheme.error else scheme.activeAccent
    val netTextColor = if (netState == TopBarNetworkState.OFFLINE) scheme.error else scheme.onSurface
    val monoStyle = MaterialTheme.typography.labelSmall.copy(
        fontFamily = scheme.labelFont,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        fontFeatureSettings = "tnum",
    )

    Row(
        modifier = modifier
            .height(38.dp)
            .background(scheme.surfaceContainerLow, RoundedCornerShape(8.dp))
            .border(1.dp, scheme.outline, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(dotColor, CircleShape),
            )
            Text(
                text = netLabel,
                style = monoStyle,
                color = netTextColor,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (showVpnActive) {
            Text(
                text = "VPN",
                style = monoStyle,
                color = scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (!compact && hasAvailableUpdateBadge) {
            Text(
                text = "UPD",
                style = monoStyle,
                color = scheme.activeAccent,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (!compact) {
            Text(
                text = "CFG",
                style = monoStyle,
                color = if (isSettingsSelected) scheme.onSurface else scheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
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
    // Material (ideia1 · Cápsula Tonal Contínua): contentor tonal contínuo (999.dp, 52.dp, padding 4.dp)
    // sem bordas 1.dp. Nothing (ideia2 · Full-Width + Telemetria): cartões mate individuais 38.dp / 8.dp com borda 1.dp.
    val isMaterial = scheme.profile.isMaterial
    val hasOuterCapsule = isMaterial
    val rowModifier = if (hasOuterCapsule) {
        Modifier
            .height(52.dp)
            .background(scheme.surfaceContainerLow.copy(alpha = 0.88f), CircleShape)
            .padding(4.dp)
    } else {
        Modifier
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isMaterial) 4.dp else 8.dp),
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
    val isMaterial = scheme.profile.isMaterial
    val isNothing = scheme.profile.isNothing
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    // Nothing (ideia2): cartões mate (#FFFFFF Dia / #121215 Noite) iguais aos blocos/ícones da direita.
    val nothingTabCardBg = if (scheme.isDay) scheme.surfaceContainer else scheme.surfaceContainerLow
    val normalBgColor = when {
        isNothing -> nothingTabCardBg
        else -> Color.Transparent
    }
    val normalTextColor = when {
        inCapsule && isMaterial -> scheme.onSurface.copy(alpha = 0.90f)
        inCapsule -> scheme.onSurface.copy(alpha = 0.84f)
        isNothing -> scheme.onSurfaceVariant
        darkCinemaTopBar -> scheme.wallpaperText.copy(alpha = 0.90f)
        else -> scheme.wallpaperText.copy(alpha = 0.88f)
    }

    val tabShape = if (isNothing) RoundedCornerShape(8.dp) else CircleShape
    val normalBorder = if (isNothing) {
        Border(
            border = BorderStroke(1.dp, scheme.outline),
            shape = tabShape,
        )
    } else {
        Border.None
    }
    val selectedBg = when {
        isMaterial -> scheme.primary
        isNothing -> nothingTabCardBg
        inCapsule -> scheme.surfaceContainerHighest.copy(alpha = 0.80f)
        else -> scheme.surfaceContainerHighest.copy(alpha = if (scheme.isDay) 0.92f else 0.88f)
    }
    val selectedText = when {
        isMaterial -> scheme.onPrimary
        isNothing -> scheme.onSurface
        else -> scheme.onSurface
    }
    val focusedBg = when {
        isMaterial -> scheme.primary
        else -> scheme.itemFocusedBg
    }
    val focusedText = when {
        isMaterial -> scheme.onPrimary
        else -> scheme.itemFocusedText
    }
    val selectedBorder = if (isNothing) {
        Border(
            border = BorderStroke(1.dp, scheme.onSurface),
            shape = tabShape,
        )
    } else {
        Border.None
    }
    val focusedBorder = when {
        isNothing -> Border(
            border = BorderStroke(1.dp, scheme.itemFocusedBorder),
            shape = tabShape,
        )
        isMaterial && scheme.isDay -> Border(
            border = BorderStroke(2.dp, scheme.onPrimaryContainer),
            shape = tabShape,
        )
        else -> Border(
            border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
            shape = tabShape,
        )
    }

    val textColor = when {
        showGradientColor -> focusedText
        isNeutralSelected -> selectedText
        else -> normalTextColor
    }

    Box(
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            selected = visuallySelected,
            onClick = { debouncer.confirmNow(onClick) },
            modifier = (when {
                isMaterial -> Modifier.height(44.dp)
                isNothing -> Modifier.height(38.dp)
                else -> Modifier
            }).then(
                if (autoSelectEnabled) {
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
            ),
            shape = SelectableSurfaceDefaults.shape(shape = tabShape),
            colors = SelectableSurfaceDefaults.colors(
                containerColor = normalBgColor,
                contentColor = normalTextColor,
                selectedContainerColor = if (suppressSelectedPill) normalBgColor else selectedBg,
                selectedContentColor = if (suppressSelectedPill) normalTextColor else selectedText,
                focusedContainerColor = focusedBg,
                focusedContentColor = focusedText,
                focusedSelectedContainerColor = focusedBg,
                focusedSelectedContentColor = focusedText,
                pressedContainerColor = focusedBg,
                pressedContentColor = focusedText,
                pressedSelectedContainerColor = focusedBg,
                pressedSelectedContentColor = focusedText,
            ),
            border = SelectableSurfaceDefaults.border(
                border = normalBorder,
                selectedBorder = if (suppressSelectedPill) normalBorder else selectedBorder,
                focusedBorder = focusedBorder,
                focusedSelectedBorder = focusedBorder,
            ),
            scale = SelectableSurfaceDefaults.scale(
                focusedScale = if (ultraLight || isNothing) 1.0f else scheme.focusScale,
                selectedScale = 1.0f,
                focusedSelectedScale = if (ultraLight || isNothing) 1.0f else scheme.focusScale,
            ),
        ) {
            val tabLabel = stringResource(destination.labelRes)
            val textShadow = when {
                inCapsule || isNothing || showGradientColor || isNeutralSelected -> Shadow.None
                !scheme.isDay -> scheme.wallpaperTextShadow
                else -> Shadow.None
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = if (isNothing) 12.dp else 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (isNothing && (visuallySelected || selected)) {
                        // Nothing (ideia2): ponto funcional #D71921 à esquerda quando a aba está ativa.
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(scheme.activeAccent, CircleShape),
                        )
                    }
                    Text(
                        text = if (isNothing) tabLabel.uppercase() else tabLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = if (isNothing) scheme.headlineFont else scheme.displayFont,
                            fontSize = if (isNothing) 12.sp else 14.sp,
                            fontWeight = when {
                                isNothing && (isNeutralSelected || showGradientColor || selected) -> FontWeight.Bold
                                isNothing -> FontWeight.SemiBold
                                else -> FontWeight.SemiBold
                            },
                            letterSpacing = if (isNothing) 0.6.sp else 0.sp,
                            shadow = textShadow,
                        ),
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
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
    inCluster: Boolean = false,
): Color = when {
    inCluster -> Color.Transparent
    darkCinemaTopBar && !scheme.isDay -> scheme.topBarFloatingBackground
    scheme.profile.isGlass -> scheme.topBarFloatingBackground
    // Nothing (ideia2 · Full-Width + Telemetria): blocos técnicos mate sólidos com borda seca 1.dp.
    scheme.profile.isNothing -> scheme.surfaceContainerLow
    // Material (ideia1 · Cápsula Tonal Contínua): sem fundo individual quando agrupado no cluster.
    scheme.profile.isMaterial -> Color.Transparent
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
    inCluster: Boolean = false,
    hasAvailableUpdateBadge: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    val visuallySelected = debouncer.isVisuallySelected(
        key = LauncherDestination.SETTINGS,
        isSelected = selected,
    )
    val isNothing = scheme.profile.isNothing
    val isMaterialCluster = scheme.profile.isMaterial && inCluster
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val btnShape = if (isNothing) RoundedCornerShape(8.dp) else CircleShape
    val btnSize = when {
        isMaterialCluster -> 40.dp
        isNothing -> 38.dp
        else -> 40.dp
    }
    val normalBg = resolveUtilityContainerColor(scheme, darkCinemaTopBar, inCluster)
    val normalIconColor = when {
        isMaterialCluster -> scheme.onSurface
        darkCinemaTopBar && !scheme.isDay -> scheme.wallpaperTextMuted
        scheme.profile.isNothing -> scheme.onSurface
        scheme.profile.isMaterial -> scheme.onSurface
        else -> scheme.onSurface
    }
    val selectedBg = when {
        isMaterialCluster -> scheme.primary
        isNothing -> scheme.itemFocusedBg
        else -> scheme.settingsSelectedBg
    }
    val selectedIconColor = when {
        isMaterialCluster -> scheme.onPrimary
        isNothing -> scheme.itemFocusedText
        else -> scheme.settingsSelectedIcon
    }
    val focusedBg = if (isMaterialCluster) scheme.primaryContainer else scheme.itemFocusedBg
    val focusedIconColor = if (isMaterialCluster) scheme.onPrimaryContainer else scheme.itemFocusedText
    val normalBorder = if (isNothing) {
        Border(BorderStroke(1.dp, scheme.outline), shape = btnShape)
    } else {
        Border.None
    }
    val selectedBorder = when {
        isMaterialCluster -> Border.None
        isNothing -> Border(BorderStroke(1.dp, scheme.activeAccent), shape = btnShape)
        else -> Border(BorderStroke(1.5.dp, scheme.settingsSelectedBorder), shape = btnShape)
    }
    val focusedBorder = when {
        isMaterialCluster -> Border(BorderStroke(2.dp, scheme.primary), shape = btnShape)
        isNothing -> Border(BorderStroke(1.5.dp, scheme.itemFocusedBorder), shape = btnShape)
        else -> Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = btnShape)
    }
    val iconTint = when {
        isFocused -> focusedIconColor
        visuallySelected -> selectedIconColor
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
            selectedContainerColor = selectedBg,
            selectedContentColor = selectedIconColor,
            focusedContainerColor = focusedBg,
            focusedContentColor = focusedIconColor,
            focusedSelectedContainerColor = focusedBg,
            focusedSelectedContentColor = focusedIconColor,
            pressedContainerColor = focusedBg,
            pressedContentColor = focusedIconColor,
            pressedSelectedContainerColor = focusedBg,
            pressedSelectedContentColor = focusedIconColor,
        ),
        border = SelectableSurfaceDefaults.border(
            border = normalBorder,
            selectedBorder = selectedBorder,
            focusedBorder = focusedBorder,
            focusedSelectedBorder = focusedBorder,
        ),
        scale = SelectableSurfaceDefaults.scale(
            focusedScale = if (ultraLight || isNothing) 1.0f else scheme.focusScale,
            selectedScale = 1.0f,
            focusedSelectedScale = if (ultraLight || isNothing) 1.0f else scheme.focusScale,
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
    inCluster: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isNothing = scheme.profile.isNothing
    val isMaterialCluster = scheme.profile.isMaterial && inCluster
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val btnShape = if (isNothing) RoundedCornerShape(8.dp) else CircleShape
    val btnSize = when {
        isMaterialCluster -> 40.dp
        isNothing -> 38.dp
        else -> 40.dp
    }
    val statusDotColor = when {
        isNothing && isVpnActive -> scheme.onSurface
        isNothing -> scheme.accent
        isVpnActive -> scheme.success
        else -> scheme.error
    }
    val normalBg = resolveUtilityContainerColor(scheme, darkCinemaTopBar, inCluster)
    val normalIconColor = when {
        isMaterialCluster -> scheme.onSurface
        darkCinemaTopBar && !scheme.isDay -> scheme.wallpaperTextMuted
        scheme.profile.isNothing -> scheme.onSurface
        scheme.profile.isMaterial -> scheme.onSurface
        else -> scheme.onSurface
    }
    val focusedBg = if (isMaterialCluster) scheme.primaryContainer else scheme.itemFocusedBg
    val focusedIconColor = if (isMaterialCluster) scheme.onPrimaryContainer else scheme.itemFocusedText
    val normalBorder = if (isNothing) {
        Border(BorderStroke(1.dp, scheme.outline), shape = btnShape)
    } else {
        Border.None
    }
    val focusedBorder = when {
        isMaterialCluster -> Border(BorderStroke(2.dp, scheme.primary), shape = btnShape)
        isNothing -> Border(BorderStroke(1.5.dp, scheme.itemFocusedBorder), shape = btnShape)
        else -> Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = btnShape)
    }
    val iconTint = if (isFocused) focusedIconColor else normalIconColor

    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = btnShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = normalBg,
            focusedContainerColor = focusedBg,
            contentColor = normalIconColor,
            focusedContentColor = focusedIconColor,
            pressedContainerColor = focusedBg,
            pressedContentColor = focusedIconColor,
        ),
        border = ClickableSurfaceDefaults.border(
            border = normalBorder,
            focusedBorder = focusedBorder,
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight || isNothing) 1.0f else scheme.focusScale,
        ),
        modifier = modifier
            .size(btnSize)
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
    inCluster: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isNothing = scheme.profile.isNothing
    val isMaterialCluster = scheme.profile.isMaterial && inCluster
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val btnShape = if (isNothing) RoundedCornerShape(8.dp) else CircleShape
    val btnSize = when {
        isMaterialCluster -> 40.dp
        isNothing -> 38.dp
        else -> 40.dp
    }
    val normalBg = resolveUtilityContainerColor(scheme, darkCinemaTopBar, inCluster)
    val normalIconColor = when {
        isMaterialCluster -> scheme.onSurface
        darkCinemaTopBar && !scheme.isDay -> scheme.wallpaperTextMuted
        scheme.profile.isNothing -> scheme.onSurface
        scheme.profile.isMaterial -> scheme.onSurface
        else -> scheme.onSurface
    }
    val focusedBg = if (isMaterialCluster) scheme.primaryContainer else scheme.itemFocusedBg
    val focusedIconColor = if (isMaterialCluster) scheme.onPrimaryContainer else scheme.itemFocusedText
    val normalBorder = if (isNothing) {
        Border(BorderStroke(1.dp, scheme.outline), shape = btnShape)
    } else {
        Border.None
    }
    val focusedBorder = when {
        isMaterialCluster -> Border(BorderStroke(2.dp, scheme.primary), shape = btnShape)
        isNothing -> Border(BorderStroke(1.5.dp, scheme.itemFocusedBorder), shape = btnShape)
        else -> Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = btnShape)
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .size(btnSize)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = btnShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = normalBg,
            contentColor = normalIconColor,
            focusedContainerColor = focusedBg,
            focusedContentColor = focusedIconColor,
            pressedContainerColor = focusedBg,
            pressedContentColor = focusedIconColor,
        ),
        border = ClickableSurfaceDefaults.border(
            border = normalBorder,
            focusedBorder = focusedBorder,
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight || isNothing) 1.0f else scheme.focusScale,
        ),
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
