package io.pureg.launcher.ui.themes.glass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.BorderStroke
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.media.NowPlayingState
import io.pureg.launcher.feature.seasonal.SeasonalBadge
import io.pureg.launcher.ui.components.DynamicMediaIsland
import io.pureg.launcher.ui.components.FocusSelectionDebouncer
import io.pureg.launcher.ui.components.SeasonalMenuBadge
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.autoSelectOnFocus
import io.pureg.launcher.ui.components.seasonalBadgeAnchorOffset
import io.pureg.launcher.ui.navigation.LauncherDestination
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Lote 1 — Barra superior exclusiva do tema `PureG Glass` (Apple tvOS):
 * pílula flutuante de vidro CENTRADA com os 4 separadores (`Início`, `Continuar a
 * Ver`, `Aplicações`, `Widgets`) e bolhas utilitárias circulares `44.dp` à direita,
 * sem caixa de pesquisa/avatar. O separador ativo usa a *White Focus Pill* tvOS
 * (branco luminoso + texto escuro). A auto-seleção imediata por foco, o
 * `debouncer` partilhado e todos os `FocusRequester` da `TopNavigationBar`
 * são preservados na íntegra.
 */
@Composable
internal fun GlassTopBarTabRow(
    primaryTabs: List<LauncherDestination>,
    currentDestination: LauncherDestination,
    onSelectDestination: (LauncherDestination) -> Unit,
    homeFocusRequester: FocusRequester,
    tabFocusRequesters: Map<LauncherDestination, FocusRequester>,
    lastPrimaryDestination: LauncherDestination?,
    dynamicIslandFocusRequester: FocusRequester,
    rightOfLeftClusterRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    hasNowPlaying: Boolean,
    layoutDirection: LayoutDirection,
    navDebouncer: FocusSelectionDebouncer,
    seasonalBadge: SeasonalBadge? = null,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    Row(
        modifier = Modifier.glassTvOsSurface(
            tokens = tokens,
            cornerRadius = 999.dp,
            ultraLight = ultraLight,
            baseColor = tokens.pillBg,
        ).padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
            }).focusProperties {
                if (downFocusRequester != null) {
                    down = downFocusRequester
                }
                applyHorizontalFocus(
                    layoutDirection = layoutDirection,
                    start = targetLeftRequester,
                    end = targetRightRequester,
                )
            }

            GlassTopBarTab(
                destination = destination,
                selected = currentDestination == destination,
                debouncer = navDebouncer,
                tokens = tokens,
                ultraLight = ultraLight,
                seasonalBadge = if (destination == LauncherDestination.HOME) seasonalBadge else null,
                onClick = { onSelectDestination(destination) },
                modifier = tabModifier,
            )
        }
    }
}

@Composable
private fun GlassTopBarTab(
    destination: LauncherDestination,
    selected: Boolean,
    debouncer: FocusSelectionDebouncer,
    tokens: GlassTvOsTokens,
    ultraLight: Boolean,
    seasonalBadge: SeasonalBadge? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val visuallySelected = debouncer.isVisuallySelected(
        key = destination,
        isSelected = selected,
    )
    val tabShape = CircleShape

    Box(
        modifier = if (seasonalBadge != null) Modifier.zIndex(2f) else Modifier,
        contentAlignment = Alignment.Center,
    ) {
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
            shape = SelectableSurfaceDefaults.shape(shape = tabShape),
            colors = SelectableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = tokens.text.copy(alpha = 0.80f),
                selectedContainerColor = tokens.cardHover,
                selectedContentColor = tokens.text,
                focusedContainerColor = tokens.focusBg,
                focusedContentColor = tokens.focusText,
                focusedSelectedContainerColor = tokens.focusBg,
                focusedSelectedContentColor = tokens.focusText,
                pressedContainerColor = tokens.focusBg,
                pressedContentColor = tokens.focusText,
                pressedSelectedContainerColor = tokens.focusBg,
                pressedSelectedContentColor = tokens.focusText,
            ),
            border = SelectableSurfaceDefaults.border(
                border = Border.None,
                selectedBorder = Border(BorderStroke(1.dp, tokens.border), shape = tabShape),
                focusedBorder = Border(BorderStroke(LocalPureGVisualScheme.current.focusBorderWidth, LocalPureGVisualScheme.current.focusRingColor), shape = tabShape),
                focusedSelectedBorder = Border(BorderStroke(LocalPureGVisualScheme.current.focusBorderWidth, LocalPureGVisualScheme.current.focusRingColor), shape = tabShape),
            ),
            scale = SelectableSurfaceDefaults.scale(
                focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_TAB,
                selectedScale = 1.0f,
                focusedSelectedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_TAB,
            ),
        ) {
            Text(
                text = stringResource(destination.labelRes),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = LocalPureGVisualScheme.current.displayFont,
                    fontSize = 15.sp,
                    fontWeight = if (visuallySelected || isFocused) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = when {
                    isFocused -> tokens.focusText
                    visuallySelected -> tokens.text
                    else -> tokens.text.copy(alpha = 0.80f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
        if (seasonalBadge != null) {
            val badgeOffset = seasonalBadgeAnchorOffset(
                badge = seasonalBadge,
                isNothing = false,
                isGlass = true,
            )
            SeasonalMenuBadge(
                badge = seasonalBadge,
                isOnLightPill = isFocused || visuallySelected,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = badgeOffset.x, y = badgeOffset.y)
                    .zIndex(3f),
            )
        }
    }
}

/**
 * Cluster utilitário flutuante Glass: Ilha Dinâmica (componente partilhado) +
 * bolhas circulares `44.dp` (VPN/Rede, Notificações com badge e Definições com
 * estado ativo `tvos-bubble-active`). O encaminhamento de foco
 * (`focusRequester`/`focusProperties`/`onFocusChanged`) chega pronto do
 * chamador via `vpnModifier`/`notificationsModifier`/`settingsModifier`.
 */
@Composable
fun GlassTopBarUtilityCluster(
    nowPlaying: NowPlayingState?,
    onMediaPlayPause: () -> Unit,
    onMediaSkipPrevious: () -> Unit,
    onMediaSkipNext: () -> Unit,
    onOpenNowPlayingApp: () -> Unit,
    dynamicIslandFocusRequester: FocusRequester,
    lastPrimaryTabRequester: FocusRequester?,
    rightOfLeftClusterRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    showVpnButton: Boolean,
    isVpnActive: Boolean,
    onVpnClick: () -> Unit,
    vpnModifier: Modifier,
    showNotificationsButton: Boolean,
    notificationsBadgeCount: Int,
    onNotificationsClick: () -> Unit,
    notificationsModifier: Modifier,
    isSettingsSelected: Boolean,
    hasAvailableUpdateBadge: Boolean = false,
    onSettingsClick: () -> Unit,
    settingsModifier: Modifier,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
    ) {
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

        io.pureg.launcher.ui.navigation.TopBarNetworkStatusIcon(
            tintOverride = tokens.text.copy(alpha = 0.80f),
        )

        if (showVpnButton) {
            GlassUtilityBubble(
                tokens = tokens,
                ultraLight = ultraLight,
                iconPainterRes = R.drawable.ic_dns,
                contentDescription = stringResource(R.string.top_bar_vpn_label),
                statusDotColor = if (isVpnActive) scheme.success else scheme.error,
                onClick = onVpnClick,
                modifier = vpnModifier,
            )
        }

        if (showNotificationsButton) {
            GlassUtilityBubble(
                tokens = tokens,
                ultraLight = ultraLight,
                iconPainterRes = R.drawable.ic_play_store,
                contentDescription = stringResource(R.string.apps_tab_play_store),
                badgeCount = notificationsBadgeCount,
                onClick = onNotificationsClick,
                modifier = notificationsModifier.semantics { testTag = "topbar_notifications" },
            )
        }

        GlassUtilityBubble(
            tokens = tokens,
            ultraLight = ultraLight,
            iconVector = Icons.Rounded.Settings,
            contentDescription = stringResource(R.string.nav_settings),
            selected = isSettingsSelected,
            statusDotColor = if (hasAvailableUpdateBadge) scheme.success else null,
            onClick = onSettingsClick,
            modifier = settingsModifier.semantics { testTag = "topbar_settings" },
        )
    }
}

/**
 * Bolha utilitária tvOS (`tvos-bubble`): círculo `44.dp` de vidro com pílula
 * branca luminosa no foco (escala `1.08`, omitida no Modo Ultra-Leve) e estado
 * ativo (`tvos-bubble-active`) em branco.
 */
@Composable
fun GlassUtilityBubble(
    tokens: GlassTvOsTokens,
    ultraLight: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconPainterRes: Int? = null,
    iconVector: ImageVector? = null,
    badgeCount: Int = 0,
    statusDotColor: Color? = null,
    selected: Boolean = false,
) {
    var isFocused by remember { mutableStateOf(false) }
    val scheme = LocalPureGVisualScheme.current
    val btnShape = CircleShape
    val container = when {
        isFocused -> tokens.focusBg
        selected -> tokens.cardHover
        else -> tokens.pillBg
    }
    val content = when {
        isFocused -> tokens.focusText
        selected -> tokens.text
        else -> tokens.text.copy(alpha = 0.90f)
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .size(GlassTvOsDimensions.bubbleSize)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = btnShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = container,
            contentColor = content,
            focusedContainerColor = tokens.focusBg,
            focusedContentColor = tokens.focusText,
            pressedContainerColor = tokens.focusBg,
            pressedContentColor = tokens.focusText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, if (selected) scheme.focusRingColor.copy(alpha = 0.55f) else tokens.border), shape = btnShape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = btnShape),
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = if (ultraLight || !LocalPerformanceProfile.current.enableHeavyShadowsAndGlow) {
                Glow.None
            } else {
                Glow(elevationColor = Color.Black.copy(alpha = 0.45f), elevation = 18.dp)
            },
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_BUBBLE,
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val iconTint = if (isFocused) tokens.focusText else content
            when {
                iconPainterRes != null -> Icon(
                    painter = painterResource(iconPainterRes),
                    contentDescription = contentDescription,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
                iconVector != null -> Icon(
                    imageVector = iconVector,
                    contentDescription = contentDescription,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }
            statusDotColor?.let { dot ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                        .size(8.dp)
                        .background(dot, CircleShape)
                        .border(1.dp, scheme.surfaceContainerLowest, CircleShape),
                )
            }
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-4).dp)
                        .defaultMinSize(minWidth = 22.dp, minHeight = 22.dp)
                        .background(scheme.notificationBadgeBg, RoundedCornerShape(999.dp)),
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
