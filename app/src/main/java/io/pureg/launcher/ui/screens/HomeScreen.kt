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
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.prismaGlassBrush
import io.pureg.launcher.ui.theme.prismaNavBrush
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private enum class HomeArchetype {
    ZEN,
    CLOCK_PLUS_DYNAMIC,
    TRIO_DOCK,
}

private fun PureGDesignProfile.homeArchetype(): HomeArchetype = when (this) {
    PureGDesignProfile.MATERIAL_TONAL,
    PureGDesignProfile.GLASS_CRISTAL,
    PureGDesignProfile.NOTHING_DOT -> HomeArchetype.ZEN

    PureGDesignProfile.MATERIAL_EXPRESSIVE,
    PureGDesignProfile.GLASS_PRISMA,
    PureGDesignProfile.NOTHING_GLYPH -> HomeArchetype.CLOCK_PLUS_DYNAMIC

    PureGDesignProfile.MATERIAL_OLED,
    PureGDesignProfile.GLASS_MONOCHROME,
    PureGDesignProfile.NOTHING_MONO -> HomeArchetype.TRIO_DOCK
}

/**
 * Ecrã Início cinematográfico:
 * - Wallpaper 100% vivo em cima/centro (scrim apenas nos ~150.dp inferiores atrás da dock);
 * - Relógio e meteorologia tipográficos flutuantes com sombra suave nos 3 arquétipos;
 * - Apenas cartões com conteúdo real (*A Seguir*, *A Tocar*, *Mensagem Pessoal*), zero blocos vazios ou fallback DNS;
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
    val archetype = scheme.profile.homeArchetype()
    val cardMessage = personalMessageState.activeMessage?.takeIf { personalMessageState.isEnabled }
    val upNextItem = remember(uiState.watchNextData.watchNextItems, uiState.watchNextData.items) {
        uiState.watchNextData.watchNextItems.firstOrNull()
            ?: uiState.watchNextData.items.firstOrNull()
    }
    val hasUpNextCard = archetype == HomeArchetype.CLOCK_PLUS_DYNAMIC && upNextItem != null
    val hasTopRightFocusableCard = cardMessage != null || hasUpNextCard

    val hasDynamicScene = uiState.dynamicWallpaperUiState.isEnabled && uiState.dynamicWallpaperUiState.scene != null
    val bottomDockScrimAlpha = when {
        hasDynamicScene -> if (scheme.isDay) 0.42f else 0.52f
        !scheme.isDay -> 0.45f
        else -> 0f
    }
    val bottomDockScrimColor = Color(0xFF090C11)

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        // Wallpaper 100% vivo em cima/centro; gradiente suave apenas nos 150.dp inferiores atrás da dock.
        if (bottomDockScrimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(150.dp)
                    .drawWithCache {
                        val dockBrush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.45f to bottomDockScrimColor.copy(alpha = bottomDockScrimAlpha * 0.42f),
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
                archetype = archetype,
                hasDynamicScene = hasDynamicScene,
                cardMessage = cardMessage,
                isMessageRevealed = personalMessageState.isRevealed,
                upNextItem = upNextItem,
                onRevealPersonalMessage = onRevealPersonalMessage,
                onOpenMessageReader = { message -> readerDialogMessage = message },
                onDateChanged = onPersonalMessageDateChanged,
                onOpenUpNext = {
                    if (upNextItem != null) {
                        onOpenWatchNextProgram(upNextItem)
                    } else {
                        onOpenWatchNextTab()
                    }
                },
                topBarFocusRequester = topBarFocusRequester,
                favoritesFocusRequester = firstFavoriteFocusRequester,
                topRightCardFocusRequester = topRightCardFocusRequester,
                modifier = Modifier
                    .semantics { testTag = "home_top_header" }
                    .padding(horizontal = 48.dp),
            )

            Spacer(modifier = Modifier.weight(1f))

            HomeFavoritesShelf(
                archetype = archetype,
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
    archetype: HomeArchetype,
    hasDynamicScene: Boolean,
    cardMessage: ResolvedPersonalMessage?,
    isMessageRevealed: Boolean,
    upNextItem: WatchNextProgramItem?,
    onRevealPersonalMessage: (String) -> Unit,
    onOpenMessageReader: (ResolvedPersonalMessage) -> Unit,
    onDateChanged: (LocalDate) -> Unit,
    onOpenUpNext: () -> Unit,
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
    val dateText = remember(zonedNow, locale) {
        zonedNow.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }
    val shortDateText = remember(zonedNow, locale) {
        zonedNow.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }
    val weatherCompact = formatWeatherCompact(uiState.weatherState)

    val handleMessageClick: (ResolvedPersonalMessage) -> Unit = { msg ->
        if (!isMessageRevealed) {
            onRevealPersonalMessage(msg.signature)
        } else {
            onOpenMessageReader(msg)
        }
    }

    when (archetype) {
        HomeArchetype.ZEN -> HomeZenTopStrip(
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

        HomeArchetype.CLOCK_PLUS_DYNAMIC -> HomeExpressiveTopSection(
            scheme = scheme,
            hasDynamicScene = hasDynamicScene,
            timeText = timeText,
            dateText = dateText,
            shortDateText = shortDateText,
            weatherCompact = weatherCompact,
            upNextItem = upNextItem,
            cardMessage = cardMessage,
            isMessageRevealed = isMessageRevealed,
            onOpenUpNext = onOpenUpNext,
            onMessageClick = handleMessageClick,
            topBarFocusRequester = topBarFocusRequester,
            favoritesFocusRequester = favoritesFocusRequester,
            topRightCardFocusRequester = topRightCardFocusRequester,
            modifier = modifier,
        )

        HomeArchetype.TRIO_DOCK -> HomeTrioTopSection(
            scheme = scheme,
            hasDynamicScene = hasDynamicScene,
            uiState = uiState,
            timeText = timeText,
            dateText = dateText,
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
}

private fun homeCardContainerColor(scheme: PureGVisualScheme): Color = when {
    scheme.profile.isGlass -> scheme.hudSurface
    scheme.profile == PureGDesignProfile.MATERIAL_OLED || scheme.profile.isNothing ->
        scheme.surfaceDim.copy(alpha = 0.86f)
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
    val (fg, sub, shadow) = homeFloatingInkColors(scheme, hasDynamicScene)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = scheme.displayFont,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    shadow = shadow,
                ),
                color = fg,
            )
            Text(
                text = "·",
                style = MaterialTheme.typography.bodyLarge.copy(shadow = shadow),
                color = sub,
            )
            Icon(
                painter = painterResource(id = R.drawable.ic_weather),
                contentDescription = null,
                tint = if (isDot) scheme.error else fg,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (isDot) weatherCompact.uppercase() else weatherCompact,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = if (isDot) scheme.labelFont else scheme.bodyFont,
                    shadow = shadow,
                ),
                color = sub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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

/**
 * Arquitetura 2 — **Relógio Tipográfico + Cartão Dinâmico Opcional** (`Material Expressive`, `Glass Prisma`, `Nothing Glyph`).
 */
@Composable
private fun HomeExpressiveTopSection(
    scheme: PureGVisualScheme,
    hasDynamicScene: Boolean,
    timeText: String,
    dateText: String,
    shortDateText: String,
    weatherCompact: String,
    upNextItem: WatchNextProgramItem?,
    cardMessage: ResolvedPersonalMessage?,
    isMessageRevealed: Boolean,
    onOpenUpNext: () -> Unit,
    onMessageClick: (ResolvedPersonalMessage) -> Unit,
    topBarFocusRequester: FocusRequester?,
    favoritesFocusRequester: FocusRequester?,
    topRightCardFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
) {
    val upNextFocusRequester = remember { FocusRequester() }
    val messageFocusRequester = remember { FocusRequester() }
    val layoutDirection = LocalLayoutDirection.current
    val (fg, sub, shadow) = homeFloatingInkColors(scheme, hasDynamicScene)
    val hasRightCards = upNextItem != null || cardMessage != null

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Coluna Esquerda: Relógio e meteorologia tipográficos flutuantes (sem caixas pesadas)
        Box(modifier = Modifier.weight(0.95f)) {
            when (scheme.profile) {
                PureGDesignProfile.MATERIAL_EXPRESSIVE,
                PureGDesignProfile.GLASS_PRISMA -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = scheme.displayFont,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold,
                                fontSize = 54.sp,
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
                                tint = if (scheme.profile == PureGDesignProfile.MATERIAL_EXPRESSIVE) scheme.primary else fg,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "$dateText · $weatherCompact",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = scheme.bodyFont,
                                    shadow = shadow,
                                ),
                                color = sub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                else -> {
                    // NOTHING_GLYPH: anel LED circular Glyph + hora e meta flutuantes
                    val trackColor = fg.copy(alpha = 0.28f)
                    val arcColor = fg
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Canvas(modifier = Modifier.size(52.dp)) {
                            val stroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                            drawCircle(
                                color = trackColor,
                                style = Stroke(width = 2.2.dp.toPx()),
                            )
                            drawArc(
                                color = arcColor,
                                startAngle = -90f,
                                sweepAngle = 90f,
                                useCenter = false,
                                style = stroke,
                            )
                            drawArc(
                                color = arcColor,
                                startAngle = 90f,
                                sweepAngle = 70f,
                                useCenter = false,
                                style = stroke,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = scheme.displayFont,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 50.sp,
                                    letterSpacing = 1.2.sp,
                                    shadow = shadow,
                                ),
                                color = fg,
                            )
                            Text(
                                text = "${shortDateText.uppercase()} · ${weatherCompact.uppercase()}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = scheme.labelFont,
                                    fontSize = 13.sp,
                                    shadow = shadow,
                                ),
                                color = sub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Coluna Direita: mostrada apenas quando existe conteúdo real (A Seguir ou Mensagem Pessoal)
        if (hasRightCards) {
            Column(
                modifier = Modifier.weight(1.05f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (upNextItem != null) {
                    HomeUpNextDynamicCard(
                        scheme = scheme,
                        item = upNextItem,
                        onClick = onOpenUpNext,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(upNextFocusRequester)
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
                                if (cardMessage != null) {
                                    down = messageFocusRequester
                                } else if (favoritesFocusRequester != null) {
                                    down = favoritesFocusRequester
                                }
                            },
                    )
                }

                if (cardMessage != null) {
                    HomeCompactMessagePill(
                        message = cardMessage,
                        isRevealed = isMessageRevealed,
                        scheme = scheme,
                        onClick = { onMessageClick(cardMessage) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(messageFocusRequester)
                            .then(
                                if (upNextItem == null && topRightCardFocusRequester != null) {
                                    Modifier.focusRequester(topRightCardFocusRequester)
                                } else {
                                    Modifier
                                },
                            )
                            .focusProperties {
                                val resolvedUp = if (upNextItem != null) upNextFocusRequester else topBarFocusRequester
                                if (resolvedUp != null) {
                                    up = resolvedUp
                                }
                                if (upNextItem == null && topBarFocusRequester != null) {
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
    }
}

@Composable
private fun HomeUpNextDynamicCard(
    scheme: PureGVisualScheme,
    item: WatchNextProgramItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(scheme.cardRadius)
    val isExpressive = scheme.profile == PureGDesignProfile.MATERIAL_EXPRESSIVE
    val isPrisma = scheme.profile == PureGDesignProfile.GLASS_PRISMA
    val isGlyph = scheme.profile == PureGDesignProfile.NOTHING_GLYPH

    val restingBg = when {
        isExpressive -> scheme.tertiaryContainer.copy(alpha = 0.90f)
        isPrisma -> homeCardContainerColor(scheme)
        else -> scheme.surfaceDim.copy(alpha = 0.84f)
    }
    val restingFg = when {
        isExpressive -> scheme.onTertiaryContainer
        else -> scheme.onSurface
    }
    val restingSub = when {
        isExpressive -> scheme.onTertiaryContainer.copy(alpha = 0.85f)
        else -> scheme.onSurfaceVariant
    }

    val service = item.appLabel.ifBlank { item.packageName }.uppercase()
    val epInfo = listOfNotNull(
        item.seasonNumber?.takeIf { it.isNotBlank() }?.let { "T$it" },
        item.episodeNumber?.takeIf { it.isNotBlank() }?.let { "E$it" },
    ).joinToString(" ")
    val sourceLine = if (epInfo.isNotBlank()) "$service · $epInfo" else service
    val badgeLabel = if (isGlyph) "GLYPH · $sourceLine" else stringResource(R.string.home_up_next_badge, sourceLine)
    val mainTitle = if (!item.episodeTitle.isNullOrBlank()) "${item.title} — ${item.episodeTitle}" else item.title
    val subtitle = stringResource(R.string.home_up_next_resume)
    val ctaLabel = stringResource(R.string.home_up_next_resume)

    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = restingBg,
            contentColor = restingFg,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (isPrisma) {
                Border(BorderStroke(1.dp, prismaGlassBrush(scheme.isDay)), shape = shape)
            } else {
                Border.None
            },
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScaleLine),
    ) {
        val primaryColor = if (isFocused) scheme.itemFocusedText else restingFg
        val secondaryColor = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.85f) else restingSub
        val accentColor = when {
            isFocused -> scheme.itemFocusedText
            isExpressive -> scheme.onTertiaryContainer
            isPrisma -> scheme.primary
            else -> scheme.onSurfaceVariant
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isPrisma && !isFocused) Modifier.background(prismaNavBrush(scheme.isDay), shape) else Modifier,
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val iconBoxShape = if (isGlyph) CircleShape else RoundedCornerShape(scheme.chipRadius)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .then(
                            when {
                                isFocused -> Modifier.background(scheme.itemFocusedText.copy(alpha = 0.16f), iconBoxShape)
                                isExpressive -> Modifier.background(scheme.surfaceContainer, iconBoxShape)
                                isPrisma -> Modifier.background(scheme.primaryContainer.copy(alpha = 0.70f), iconBoxShape)
                                else -> Modifier.background(scheme.surfaceContainerHigh, iconBoxShape)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = when {
                            isFocused -> scheme.itemFocusedText
                            isExpressive -> scheme.tertiary
                            isPrisma -> scheme.primary
                            else -> scheme.onSurface
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontSize = 12.sp,
                            letterSpacing = if (isGlyph) 0.9.sp else 0.3.sp,
                        ),
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = mainTitle,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = scheme.headlineFont,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = primaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = if (isGlyph) scheme.labelFont else scheme.bodyFont,
                        ),
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            val pillBg = when {
                isFocused -> scheme.itemFocusedText
                isExpressive -> scheme.onTertiaryContainer
                isPrisma -> scheme.primary
                else -> scheme.onSurface
            }
            val pillFg = when {
                isFocused -> scheme.itemFocusedBg
                isExpressive -> scheme.tertiaryContainer
                isPrisma -> scheme.onPrimary
                else -> scheme.surfaceDim
            }
            Text(
                text = if (isGlyph) ctaLabel.uppercase() else ctaLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = if (isGlyph) scheme.labelFont else scheme.bodyFont,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = pillFg,
                modifier = Modifier
                    .background(pillBg, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * Arquitetura 3 — **Trio Limpo + Dock** (`Material OLED`, `Glass Monocromo`, `Nothing Mono`):
 * relógio + meteorologia tipográficos flutuantes e apenas cartões com conteúdo real (Mensagem Pessoal
 * e/ou A Tocar). Zero caixas vazias permanentes ou fallback técnico DNS.
 */
@Composable
private fun HomeTrioTopSection(
    scheme: PureGVisualScheme,
    hasDynamicScene: Boolean,
    uiState: LauncherUiState,
    timeText: String,
    dateText: String,
    weatherCompact: String,
    cardMessage: ResolvedPersonalMessage?,
    isMessageRevealed: Boolean,
    onMessageClick: (ResolvedPersonalMessage) -> Unit,
    topBarFocusRequester: FocusRequester?,
    favoritesFocusRequester: FocusRequester?,
    topRightCardFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
) {
    val isOled = scheme.profile == PureGDesignProfile.MATERIAL_OLED
    val isMono = scheme.profile == PureGDesignProfile.NOTHING_MONO
    val layoutDirection = LocalLayoutDirection.current
    val (fg, sub, shadow) = homeFloatingInkColors(scheme, hasDynamicScene)
    val nowPlaying = uiState.nowPlaying
    val hasRightContent = cardMessage != null || nowPlaying != null

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Coluna esquerda: Hora & Meteorologia tipográficos flutuantes
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = scheme.displayFont,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                    fontSize = 52.sp,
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
                    tint = if (isOled) scheme.primary else fg,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = if (isMono) {
                        "${dateText.uppercase()} · ${weatherCompact.uppercase()}"
                    } else {
                        "$dateText · $weatherCompact"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = if (isMono) scheme.labelFont else scheme.bodyFont,
                        shadow = shadow,
                    ),
                    color = sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Coluna direita: só aparece se existir Mensagem Pessoal ou média em reprodução
        if (hasRightContent) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (cardMessage != null) {
                    HomeCompactMessagePill(
                        message = cardMessage,
                        isRevealed = isMessageRevealed,
                        scheme = scheme,
                        onClick = { onMessageClick(cardMessage) },
                        modifier = Modifier
                            .fillMaxWidth()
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

                if (nowPlaying != null) {
                    val cardShape = RoundedCornerShape(scheme.cardRadius)
                    val mediaAccent = if (isOled) scheme.success else scheme.primary
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(homeCardContainerColor(scheme), cardShape)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_music_note),
                            contentDescription = null,
                            tint = mediaAccent,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = nowPlaying.title.ifBlank { stringResource(R.string.home_now_playing_title) },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val artistOrApp = nowPlaying.artist.takeIf { it.isNotBlank() } ?: nowPlaying.appLabel
                            if (artistOrApp.isNotBlank()) {
                                Text(
                                    text = if (isMono) artistOrApp.uppercase() else artistOrApp,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = if (isMono) scheme.labelFont else scheme.bodyFont,
                                        fontSize = 14.sp,
                                    ),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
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
    val isPrisma = scheme.profile == PureGDesignProfile.GLASS_PRISMA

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
            border = if (isPrisma) {
                Border(BorderStroke(1.dp, prismaGlassBrush(scheme.isDay)), shape = shape)
            } else {
                Border.None
            },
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
            val accent = when {
                isFocused -> scheme.itemFocusedText
                isDot -> scheme.error
                else -> scheme.primary
            }

            Row(
                modifier = Modifier
                    .then(
                        if (isPrisma && !isFocused) Modifier.background(prismaNavBrush(scheme.isDay), shape) else Modifier,
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isDot || scheme.profile == PureGDesignProfile.NOTHING_GLYPH) {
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
                    color = accent,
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
    archetype: HomeArchetype,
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
        horizontalAlignment = if (archetype == HomeArchetype.TRIO_DOCK) Alignment.CenterHorizontally else Alignment.Start,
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
        } else if (archetype != HomeArchetype.TRIO_DOCK && favoriteApps.isNotEmpty()) {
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
                        fontFamily = if (isNothing) scheme.labelFont else scheme.headlineFont,
                        fontSize = if (isNothing) 13.sp else 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = if (isNothing) 0.9.sp else 0.sp,
                        shadow = shadow,
                    ),
                    color = if (scheme.isDay && !hasDynamicScene) scheme.onSurface else Color.White,
                )
                Text(
                    text = if (isNothing) {
                        stringResource(R.string.home_favorites_zen_hint).uppercase()
                    } else {
                        stringResource(R.string.home_favorites_zen_hint)
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = if (isNothing) scheme.labelFont else scheme.bodyFont,
                        fontSize = 14.sp,
                        shadow = shadow,
                    ),
                    color = if (scheme.isDay && !hasDynamicScene) subColor else Color.White.copy(alpha = 0.80f),
                )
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
            val isDock = archetype == HomeArchetype.TRIO_DOCK
            val hasShelfTray = isDock || scheme.profile.isGlass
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
                    modifier = if (isDock) Modifier.wrapContentWidth() else Modifier.fillMaxWidth(),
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
                val trayShape = when {
                    isDock && scheme.profile != PureGDesignProfile.MATERIAL_OLED -> CircleShape
                    else -> RoundedCornerShape(scheme.cardRadius)
                }
                val trayContainer = homeCardContainerColor(scheme)
                val trayBorder = when (scheme.profile) {
                    PureGDesignProfile.GLASS_PRISMA -> Border(BorderStroke(1.dp, prismaGlassBrush(scheme.isDay)), shape = trayShape)
                    PureGDesignProfile.GLASS_CRISTAL,
                    PureGDesignProfile.GLASS_MONOCHROME -> Border(BorderStroke(1.dp, scheme.hudBorder), shape = trayShape)
                    else -> Border.None
                }
                Surface(
                    modifier = Modifier
                        .padding(horizontal = 48.dp)
                        .then(if (isDock) Modifier.widthIn(max = 864.dp) else Modifier.fillMaxWidth()),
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
