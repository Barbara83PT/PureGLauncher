package io.pureg.launcher.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.AppIconMetrics
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.personalmessage.ResolvedPersonalMessage
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.AppTileSource
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.PersonalMessageReaderDialog
import io.pureg.launcher.ui.components.PureGAppIconCard
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.SelectFavoritesDialog
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.theme.LocalClockTickMillisFlow
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.themes.material.MaterialHomeFavoritesShelf
import io.pureg.launcher.ui.theme.PureGVisualScheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Ecrã Início cinematográfico:
 * - Wallpaper 100% vivo em cima/centro (scrim apenas nos ~150.dp inferiores atrás da dock);
 * - Relógio e meteorologia tipográficos flutuantes com sombra suave;
 * - Apenas cartões com conteúdo real (*Mensagem Pessoal*), zero blocos vazios ou fallback DNS;
 * - Dock de favoritas justa (`vertical = 12.dp`) + botão discreto `+ Gerir` no fim da fila.
 */
@Composable
fun HomeScreen(
    uiState: LauncherUiState,
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenAppMenu: (InstalledApp) -> Unit,
    onMoveFavoriteDelta: (Int) -> Unit,
    onFinishMoveMode: () -> Unit,
    onBrowseApps: () -> Unit,
    onRevealPersonalMessage: (String) -> Unit,
    onPersonalMessageForeground: () -> Unit,
    onPersonalMessageDateChanged: (LocalDate) -> Unit,
    onActionUnavailable: () -> Unit,
    onApplyFavorites: (Set<String>) -> Unit = {},
    onOpenWatchNextProgram: (WatchNextProgramItem) -> Unit = {},
    onOpenWatchNextTab: () -> Unit = {},
    modifier: Modifier = Modifier,
    topBarFocusRequester: FocusRequester? = null,
    firstFavoriteFocusRequester: FocusRequester? = null,
    topRightCardFocusRequester: FocusRequester? = null,
) {
    val moveMode = uiState.moveModeState?.takeIf { it.source == AppTileSource.HOME_FAVORITES }
    val personalMessageState = uiState.personalMessageState
    val favoritesRowState = rememberLazyListState()
    // Dono do requester de descida da TopBar: PRIMEIRO item visível (não o índice 0).
    val firstVisibleFavoriteIndex by remember(favoritesRowState) {
        derivedStateOf { favoritesRowState.firstVisibleItemIndex }
    }
    var readerDialogMessage by remember { mutableStateOf<ResolvedPersonalMessage?>(null) }
    var showSelectFavoritesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onPersonalMessageForeground()
    }

    LaunchedEffect(personalMessageState.isEnabled, personalMessageState.activeMessage?.signature) {
        if (!personalMessageState.isEnabled) {
            readerDialogMessage = null
        } else if (readerDialogMessage != null &&
            personalMessageState.activeMessage != null &&
            readerDialogMessage?.signature != personalMessageState.activeMessage.signature
        ) {
            readerDialogMessage = null
        }
    }

    val movedFavoriteIndex = moveMode?.let { active ->
        uiState.favoriteApps.indexOfFirst { it.packageName == active.packageName }
    } ?: -1

    LaunchedEffect(moveMode?.packageName, movedFavoriteIndex) {
        if (movedFavoriteIndex >= 0) {
            favoritesRowState.animateScrollToItem(movedFavoriteIndex)
        }
    }

    val scheme = LocalPureGVisualScheme.current
    val cardMessage = personalMessageState.activeMessage?.takeIf { personalMessageState.isEnabled }
    val hasTopRightFocusableCard = cardMessage != null

    val hasDynamicScene = uiState.dynamicWallpaperUiState.isEnabled && uiState.dynamicWallpaperUiState.scene != null
    val bottomDockScrimAlpha = when {
        scheme.profile.isGlass && scheme.isDay -> 0.14f
        hasDynamicScene -> if (scheme.isDay) 0.36f else 0.78f
        !scheme.isDay -> 0.65f
        else -> 0f
    }
    val bottomDockScrimColor = if (scheme.isDay && !hasDynamicScene) scheme.surface else scheme.readabilityScrim

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        // Wallpaper 100% vivo na metade superior; gradiente cinematográfico suave apenas nos 150.dp inferiores.
        if (bottomDockScrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(150.dp)
                    .drawWithCache {
                        val dockBrush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to bottomDockScrimColor.copy(alpha = bottomDockScrimAlpha * 0.45f),
                            1.0f to bottomDockScrimColor.copy(alpha = bottomDockScrimAlpha),
                        )
                        onDrawBehind {
                            drawRect(brush = dockBrush)
                        }
                    },
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            HomeTopHeader(
                uiState = uiState,
                hasDynamicScene = hasDynamicScene,
                cardMessage = cardMessage,
                isMessageRevealed = personalMessageState.isRevealed,
                onRevealPersonalMessage = onRevealPersonalMessage,
                onOpenMessageReader = { message -> readerDialogMessage = message },
                onDateChanged = onPersonalMessageDateChanged,
                topBarFocusRequester = topBarFocusRequester,
                favoritesFocusRequester = firstFavoriteFocusRequester,
                topRightCardFocusRequester = topRightCardFocusRequester,
                modifier = Modifier
                    .semantics { testTag = "home_top_header" }
                    .padding(horizontal = 48.dp),
            )

            Spacer(modifier = Modifier.weight(1f))

            if (scheme.profile.isMaterial) {
                MaterialHomeFavoritesShelf(
                    hasDynamicScene = hasDynamicScene,
                    favoriteApps = uiState.favoriteApps,
                    iconMetrics = uiState.appIconMetrics,
                    moveMode = moveMode,
                    favoritesRowState = favoritesRowState,
                    firstVisibleFavoriteIndex = firstVisibleFavoriteIndex,
                    onLaunchApp = onLaunchApp,
                    onOpenAppMenu = onOpenAppMenu,
                    onMoveFavoriteDelta = onMoveFavoriteDelta,
                    onFinishMoveMode = onFinishMoveMode,
                    onBrowseApps = { showSelectFavoritesDialog = true },
                    topBarFocusRequester = topBarFocusRequester,
                    firstFavoriteFocusRequester = firstFavoriteFocusRequester,
                    topRightCardFocusRequester = topRightCardFocusRequester,
                    hasTopRightCard = hasTopRightFocusableCard,
                    modifier = Modifier.semantics { testTag = "home_favorites_shelf" },
                )
            } else {
                HomeFavoritesShelf(
                    hasDynamicScene = hasDynamicScene,
                    favoriteApps = uiState.favoriteApps,
                    iconMetrics = uiState.appIconMetrics,
                    moveMode = moveMode,
                    favoritesRowState = favoritesRowState,
                    firstVisibleFavoriteIndex = firstVisibleFavoriteIndex,
                    onLaunchApp = onLaunchApp,
                    onOpenAppMenu = onOpenAppMenu,
                    onMoveFavoriteDelta = onMoveFavoriteDelta,
                    onFinishMoveMode = onFinishMoveMode,
                    onBrowseApps = { showSelectFavoritesDialog = true },
                    topBarFocusRequester = topBarFocusRequester,
                    firstFavoriteFocusRequester = firstFavoriteFocusRequester,
                    topRightCardFocusRequester = topRightCardFocusRequester,
                    hasTopRightCard = hasTopRightFocusableCard,
                    modifier = Modifier.semantics { testTag = "home_favorites_shelf" },
                )
            }
        }

        val activeDialogMessage = readerDialogMessage
        if (activeDialogMessage != null) {
            PersonalMessageReaderDialog(
                message = activeDialogMessage,
                onDismiss = { readerDialogMessage = null },
            )
        }

        if (showSelectFavoritesDialog) {
            SelectFavoritesDialog(
                allActiveApps = uiState.allVisibleApps,
                initialFavoritePackages = uiState.favoriteApps.map { it.packageName }.toSet(),
                onApply = { selected ->
                    showSelectFavoritesDialog = false
                    onApplyFavorites(selected)
                },
                onDismiss = { showSelectFavoritesDialog = false },
                onClosedFocusRequester = firstFavoriteFocusRequester,
            )
        }
    }
}

@Composable
private fun HomeTopHeader(
    uiState: LauncherUiState,
    hasDynamicScene: Boolean,
    cardMessage: ResolvedPersonalMessage?,
    isMessageRevealed: Boolean,
    onRevealPersonalMessage: (String) -> Unit,
    onOpenMessageReader: (ResolvedPersonalMessage) -> Unit,
    onDateChanged: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    topBarFocusRequester: FocusRequester? = null,
    favoritesFocusRequester: FocusRequester? = null,
    topRightCardFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val locale = Locale.getDefault()
    val clockTickMillis by LocalClockTickMillisFlow.current.collectAsStateWithLifecycle()
    val zonedNow = remember(clockTickMillis) {
        Instant.ofEpochMilli(clockTickMillis).atZone(ZoneId.systemDefault())
    }
    val currentDate = zonedNow.toLocalDate()
    LaunchedEffect(currentDate) {
        onDateChanged(currentDate)
    }
    val timeText = remember(zonedNow, locale) {
        zonedNow.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
    }
    val weatherCompact = formatWeatherCompact(uiState.weatherState)

    val handleMessageClick: (ResolvedPersonalMessage) -> Unit = { msg ->
        if (!isMessageRevealed) {
            onRevealPersonalMessage(msg.signature)
        } else {
            onOpenMessageReader(msg)
        }
    }

    HomeZenTopStrip(
        scheme = scheme,
        hasDynamicScene = hasDynamicScene,
        timeText = timeText,
        weatherCompact = weatherCompact,
        cardMessage = cardMessage,
        isMessageRevealed = isMessageRevealed,
        onMessageClick = handleMessageClick,
        topBarFocusRequester = topBarFocusRequester,
        favoritesFocusRequester = favoritesFocusRequester,
        topRightCardFocusRequester = topRightCardFocusRequester,
        modifier = modifier,
    )
}

private fun homeCardContainerColor(scheme: PureGVisualScheme): Color = when {
    scheme.profile.isGlass -> scheme.hudSurface
    scheme.profile.isNothing -> scheme.surfaceDim.copy(alpha = 0.86f)
    else -> scheme.cardSurface.copy(alpha = if (scheme.isDay) 0.90f else 0.82f)
}

private fun homeFloatingInkColors(
    scheme: PureGVisualScheme,
    hasDynamicScene: Boolean,
): Triple<Color, Color, androidx.compose.ui.graphics.Shadow?> = if (hasDynamicScene) {
    Triple(scheme.wallpaperText, scheme.wallpaperTextMuted, scheme.wallpaperTextShadow)
} else if (scheme.isDay) {
    Triple(scheme.onSurface, scheme.onSurfaceVariant, null)
} else {
    Triple(scheme.wallpaperText, scheme.wallpaperTextMuted, scheme.wallpaperTextShadow)
}

/**
 * Arquitetura 1 — **Modo Zen** (`Material Tonal`, `Glass Cristal`, `Nothing Dot`):
 * relógio + meteorologia tipográficos flutuantes com sombra suave à esquerda + mensagem opcional à direita.
 */
@Composable
private fun HomeZenTopStrip(
    scheme: PureGVisualScheme,
    hasDynamicScene: Boolean,
    timeText: String,
    weatherCompact: String,
    cardMessage: ResolvedPersonalMessage?,
    isMessageRevealed: Boolean,
    onMessageClick: (ResolvedPersonalMessage) -> Unit,
    topBarFocusRequester: FocusRequester?,
    favoritesFocusRequester: FocusRequester?,
    topRightCardFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
) {
    val layoutDirection = LocalLayoutDirection.current
    val isDot = scheme.profile == PureGDesignProfile.NOTHING_DOT
    val isGlass = scheme.profile == PureGDesignProfile.GLASS_CRISTAL
    val (fg, sub, shadow) = homeFloatingInkColors(scheme, hasDynamicScene)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        if (isGlass || isDot) {
            // Stitch Glass & Nothing: relógio hero 44–48.sp alinhado na linha de base com a meteorologia.
            Row(
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = scheme.displayFont,
                        fontFeatureSettings = "tnum",
                        fontWeight = if (isDot) FontWeight.Normal else FontWeight.SemiBold,
                        fontSize = if (isDot) 46.sp else 48.sp,
                        lineHeight = 52.sp,
                        letterSpacing = if (isDot) 1.sp else (-1).sp,
                        shadow = shadow,
                    ),
                    color = fg,
                )
                val weatherPillMod = if (isGlass) {
                    Modifier
                        .background(scheme.topBarFloatingBackground, CircleShape)
                        .border(1.dp, scheme.hudBorder, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                } else {
                    Modifier
                }
                Row(
                    modifier = weatherPillMod,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_weather),
                        contentDescription = null,
                        tint = when {
                            isDot -> scheme.primary
                            isGlass -> scheme.primary
                            else -> fg
                        },
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (isDot) weatherCompact.uppercase() else weatherCompact,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = if (isDot) scheme.headlineFont else scheme.bodyFont,
                            fontSize = if (isDot) 14.sp else 15.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = if (isDot) 0.8.sp else 0.sp,
                            shadow = if (isGlass) null else shadow,
                        ),
                        color = if (isGlass) scheme.onSurface else fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            // Stitch Material Tonal: relógio cinematográfico 44.sp + meteorologia logo abaixo à esquerda.
            Column(
                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = scheme.displayFont,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                        fontSize = 48.sp,
                        lineHeight = 52.sp,
                        letterSpacing = (-0.6).sp,
                        shadow = shadow,
                    ),
                    color = fg,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_weather),
                        contentDescription = null,
                        tint = if (scheme.profile.isMaterial) scheme.primary else scheme.tertiary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = weatherCompact,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            shadow = shadow,
                        ),
                        color = sub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (cardMessage != null) {
            HomeCompactMessagePill(
                message = cardMessage,
                isRevealed = isMessageRevealed,
                scheme = scheme,
                onClick = { onMessageClick(cardMessage) },
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .then(
                        if (topRightCardFocusRequester != null) {
                            Modifier.focusRequester(topRightCardFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                    .focusProperties {
                        if (topBarFocusRequester != null) {
                            up = topBarFocusRequester
                            applyHorizontalFocus(layoutDirection = layoutDirection, start = topBarFocusRequester)
                        }
                        if (favoritesFocusRequester != null) {
                            down = favoritesFocusRequester
                        }
                    },
            )
        }
    }
}

@Composable
private fun HomeCompactMessagePill(
    message: ResolvedPersonalMessage,
    isRevealed: Boolean,
    scheme: PureGVisualScheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(scheme.chipRadius)
    val bg = homeCardContainerColor(scheme)
    val isDot = scheme.profile == PureGDesignProfile.NOTHING_DOT

    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = bg,
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScaleLine),
    ) {
        AnimatedContent(
            targetState = isRevealed,
            transitionSpec = {
                if (ultraLight) {
                    fadeIn(tween(110)) togetherWith fadeOut(tween(90))
                } else {
                    (fadeIn(tween(200)) + expandVertically(tween(200))) togetherWith fadeOut(tween(140))
                }
            },
            label = "personal_message_reveal",
        ) { revealed ->
            val text = if (revealed) message.messageText else message.promptText
            val fg = if (isFocused) scheme.itemFocusedText else scheme.onSurface

            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isDot) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(if (isDot && !isFocused) scheme.error else fg, CircleShape),
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_message_envelope),
                        contentDescription = null,
                        tint = if (isFocused) fg else scheme.tertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = if (scheme.profile.isNothing) {
                        "OK"
                    } else if (!revealed) {
                        stringResource(R.string.personal_message_tap_to_reveal)
                    } else {
                        "OK"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = scheme.labelFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = if (isFocused) {
                        scheme.itemFocusedText
                    } else if (isDot) {
                        scheme.error
                    } else {
                        scheme.primary
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun formatWeatherCompact(state: WeatherState): String {
    if (!state.isConfigured) {
        return stringResource(R.string.weather_not_configured)
    }
    if (state.isLoading && state.temperatureCelsius == null) {
        return stringResource(R.string.weather_loading)
    }
    val temp = state.temperatureCelsius ?: return stringResource(R.string.weather_error)
    val condition = stringResource(state.conditionLabelRes())
    val suffix = when {
        state.isFallbackCity -> " · " + stringResource(R.string.weather_fallback_city)
        state.isStale -> " · " + stringResource(R.string.weather_stale)
        else -> ""
    }
    return "$temp°C $condition$suffix"
}

/**
 * Prateleira de Aplicações Favoritas justa + botão discreto `+ Gerir` no fim da fila.
 */
@Composable
private fun HomeFavoritesShelf(
    hasDynamicScene: Boolean,
    favoriteApps: List<InstalledApp>,
    iconMetrics: AppIconMetrics,
    moveMode: io.pureg.launcher.ui.AppMoveModeState?,
    favoritesRowState: androidx.compose.foundation.lazy.LazyListState,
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
    firstVisibleFavoriteIndex: Int = 0,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val layoutDirection = LocalLayoutDirection.current
    val (_, subColor, shadow) = homeFloatingInkColors(scheme, hasDynamicScene)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    style = MaterialTheme.typography.bodyMedium.copy(shadow = shadow),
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isNothing) {
                        stringResource(R.string.home_favorites_title).uppercase()
                    } else {
                        stringResource(R.string.home_favorites_title)
                    },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = if (isNothing) scheme.headlineFont else scheme.headlineFont,
                        fontSize = if (isNothing) 14.sp else 18.sp,
                        fontWeight = if (isNothing) FontWeight.Bold else FontWeight.SemiBold,
                        letterSpacing = if (isNothing) 1.5.sp else 0.sp,
                        shadow = shadow,
                    ),
                    color = if (scheme.isDay && !hasDynamicScene) scheme.onSurface else scheme.wallpaperText,
                )
                val hintPillMod = if (!isNothing) {
                    Modifier
                        .background(scheme.topBarFloatingBackground, CircleShape)
                        .then(
                            if (scheme.profile.isGlass) {
                                Modifier.border(1.dp, scheme.hudBorder, CircleShape)
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                } else {
                    Modifier
                }
                Box(modifier = hintPillMod) {
                    Text(
                        text = if (isNothing) {
                            stringResource(R.string.home_favorites_zen_hint).uppercase()
                        } else {
                            stringResource(R.string.home_favorites_zen_hint)
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = if (isNothing) scheme.headlineFont else scheme.bodyFont,
                            fontSize = 14.sp,
                            letterSpacing = if (isNothing) 0.4.sp else 0.sp,
                            shadow = if (isNothing) shadow else null,
                        ),
                        color = if (isNothing) {
                            if (scheme.isDay && !hasDynamicScene) subColor else scheme.wallpaperTextMuted
                        } else {
                            scheme.onSurfaceVariant
                        },
                    )
                }
            }
        }

        if (favoriteApps.isEmpty()) {
            val emptyUpTarget = if (hasTopRightCard && topRightCardFocusRequester != null) {
                topRightCardFocusRequester
            } else {
                topBarFocusRequester
            }
            io.pureg.launcher.ui.components.FavoritesEmptyState(
                onBrowseApps = onBrowseApps,
                firstFocusRequester = firstFavoriteFocusRequester,
                upFocusRequester = emptyUpTarget,
            )
        } else {
            val hasShelfTray = scheme.profile.isGlass
            val tileLabelColor = when {
                hasShelfTray -> scheme.onSurface
                hasDynamicScene -> Color.White
                scheme.isDay -> scheme.onSurface
                else -> Color.White
            }
            // Dock justa aos ícones (`12.dp` vertical interno); quando dentro de tray, sem padding duplo `48+48`.
            val rowContentPadding = if (hasShelfTray) {
                PaddingValues(horizontal = 18.dp, vertical = 12.dp)
            } else {
                PaddingValues(horizontal = 48.dp, vertical = 12.dp)
            }

            val favoritesRow: @Composable () -> Unit = {
                LazyRow(
                    state = favoritesRowState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = rowContentPadding,
                    horizontalArrangement = Arrangement.spacedBy(iconMetrics.rowSpacing),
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
                        PureGAppIconCard(
                            app = app,
                            metrics = iconMetrics,
                            indexInContainer = index,
                            isBeingMoved = moveMode?.packageName == app.packageName,
                            gridColumns = 1,
                            onClick = { onLaunchApp(app) },
                            onLongClick = { onOpenAppMenu(app) },
                            onMoveDelta = onMoveFavoriteDelta,
                            onFinishMove = onFinishMoveMode,
                            showFavoriteBadge = false,
                            fillAvailableWidth = false,
                            labelColorOverride = tileLabelColor,
                            focusedLabelColorOverride = tileLabelColor,
                            surfaceModifier = Modifier
                                .then(
                                    if (index == firstVisibleFavoriteIndex && firstFavoriteFocusRequester != null) {
                                        Modifier.focusRequester(firstFavoriteFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                )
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
                            val upTarget = if (hasTopRightCard && topRightCardFocusRequester != null) {
                                topRightCardFocusRequester
                            } else {
                                topBarFocusRequester
                            }
                            HomeManageFavoritesButton(
                                scheme = scheme,
                                iconMetrics = iconMetrics,
                                useLightTrayInk = hasShelfTray,
                                onClick = onBrowseApps,
                                modifier = Modifier.focusProperties {
                                    if (upTarget != null) {
                                        up = upTarget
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

            if (hasShelfTray) {
                val ultraLight = LocalPerformanceProfile.current.ultraLightActive
                val trayShape = RoundedCornerShape(scheme.cardRadius)
                val trayContainer = scheme.sheetSurface
                val trayBorder = Border(BorderStroke(1.dp, scheme.sheetBorder), shape = trayShape)
                val topSpecularMod = if (!ultraLight && scheme.glassTopSpecular.alpha > 0f) {
                    Modifier.drawWithCache {
                        val strokePx = 1.dp.toPx()
                        val insetX = scheme.cardRadius.toPx().coerceAtMost(size.width * 0.25f)
                        onDrawWithContent {
                            drawContent()
                            drawLine(
                                color = scheme.glassTopSpecular,
                                start = Offset(insetX, strokePx * 0.5f),
                                end = Offset(size.width - insetX, strokePx * 0.5f),
                                strokeWidth = strokePx,
                            )
                        }
                    }
                } else {
                    Modifier
                }
                Surface(
                    modifier = Modifier
                        .padding(horizontal = 48.dp)
                        .fillMaxWidth()
                        .then(topSpecularMod),
                    shape = trayShape,
                    colors = SurfaceDefaults.colors(containerColor = trayContainer),
                    border = trayBorder,
                ) {
                    favoritesRow()
                }
            } else {
                favoritesRow()
            }
        }
    }
}

@Composable
private fun HomeManageFavoritesButton(
    scheme: PureGVisualScheme,
    iconMetrics: AppIconMetrics,
    useLightTrayInk: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(scheme.chipRadius)
    val labelText = stringResource(R.string.home_favorites_manage_short)
    val restingContainer = if (useLightTrayInk) scheme.surfaceContainerHigh.copy(alpha = 0.72f) else scheme.hudSurface
    val restingInk = if (useLightTrayInk) scheme.onSurfaceVariant else scheme.wallpaperTextMuted
    val tintColor = if (isFocused) scheme.itemFocusedText else restingInk

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            onClick = onClick,
            modifier = modifier
                .semantics { testTag = "home_manage_favorites" }
                .height(48.dp)
                .onFocusChanged { isFocused = it.isFocused },
            shape = ClickableSurfaceDefaults.shape(shape = shape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = restingContainer,
                contentColor = restingInk,
                focusedContainerColor = scheme.itemFocusedBg,
                focusedContentColor = scheme.itemFocusedText,
                pressedContainerColor = scheme.itemFocusedBg,
                pressedContentColor = scheme.itemFocusedText,
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border.None,
                focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
            ),
            scale = ClickableSurfaceDefaults.scale(
                focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = labelText,
                    tint = tintColor,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (scheme.profile.isNothing) labelText.uppercase() else labelText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = scheme.labelFont,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = tintColor,
                    maxLines = 1,
                )
            }
        }
        if (iconMetrics.rowCardWidth > 0.dp) {
            // Reserva o alinhamento vertical limpo ao lado dos ícones com etiqueta em baixo
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
