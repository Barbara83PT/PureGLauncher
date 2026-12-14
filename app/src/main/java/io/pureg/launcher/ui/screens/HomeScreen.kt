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
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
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
import io.pureg.launcher.ui.components.PureGActionRowCard
import io.pureg.launcher.ui.components.PureGAppIconCard
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.SelectFavoritesDialog
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.theme.LocalClockTickMillisFlow
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults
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
 * Ecrã Início (HomeScreen) com as 3 arquiteturas exclusivas do Stitch (9 temas × Dia/Noite):
 * - **Modo Zen** (`Material Tonal`, `Glass Cristal`, `Nothing Dot`): pílulas compactas no topo + wallpaper livre ao centro + favoritas na base.
 * - **Relógio + Cartão Dinâmico «A Seguir»** (`Material Expressive`, `Glass Prisma`, `Nothing Glyph`): relógio destaque à esquerda + «A Seguir» e Mensagem Pessoal à direita + favoritas em baixo.
 * - **Trio de Widgets + Dock** (`Material OLED`, `Glass Monocromo`, `Nothing Mono`): 3 colunas (Hora & Tempo · Mensagens & VPN · A Tocar) + dock centrada de favoritas.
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
    // Após scroll horizontal, o índice 0 sai da composição e o foco ficava sem alvo.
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
    val hasTopRightFocusableCard = cardMessage != null || archetype == HomeArchetype.CLOCK_PLUS_DYNAMIC
    val upNextItem = remember(uiState.watchNextData.watchNextItems, uiState.watchNextData.items) {
        uiState.watchNextData.watchNextItems.firstOrNull()
            ?: uiState.watchNextData.items.firstOrNull()
    }

    val scrimGradient = remember(scheme.profile, scheme.isDay, archetype) {
        val base = if (scheme.isDay) scheme.surfaceDim else scheme.surfaceDim
        when (archetype) {
            HomeArchetype.ZEN -> Brush.verticalGradient(
                0.0f to base.copy(alpha = if (scheme.isDay) 0.25f else 0.48f),
                0.45f to base.copy(alpha = 0.12f),
                1.0f to base.copy(alpha = if (scheme.isDay) 0.55f else 0.85f),
            )
            HomeArchetype.CLOCK_PLUS_DYNAMIC -> Brush.verticalGradient(
                0.0f to base.copy(alpha = if (scheme.isDay) 0.22f else 0.42f),
                1.0f to base.copy(alpha = if (scheme.isDay) 0.35f else 0.55f),
            )
            HomeArchetype.TRIO_DOCK -> Brush.verticalGradient(
                0.0f to base.copy(alpha = if (scheme.isDay) 0.35f else 0.62f),
                1.0f to base.copy(alpha = if (scheme.isDay) 0.45f else 0.72f),
            )
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimGradient),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            if (archetype != HomeArchetype.ZEN) {
                Spacer(modifier = Modifier.weight(0.45f))
            }

            HomeTopHeader(
                uiState = uiState,
                archetype = archetype,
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

            Spacer(modifier = Modifier.weight(if (archetype == HomeArchetype.ZEN) 1f else 0.55f))

            HomeFavoritesShelf(
                archetype = archetype,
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
    scheme.profile.isGlass && scheme.isDay -> scheme.surfaceContainerLowest.copy(alpha = 0.72f)
    scheme.profile.isGlass -> scheme.surface.copy(alpha = 0.56f)
    scheme.profile == PureGDesignProfile.MATERIAL_OLED || scheme.profile.isNothing ->
        scheme.surfaceDim.copy(alpha = 0.90f)
    else -> scheme.surfaceContainer.copy(alpha = if (scheme.isDay) 0.92f else 0.86f)
}

private fun homeCardBorderModifier(
    scheme: PureGVisualScheme,
    shape: androidx.compose.ui.graphics.Shape,
): Modifier = when {
    scheme.profile == PureGDesignProfile.GLASS_PRISMA ->
        Modifier.border(1.2.dp, prismaGlassBrush(scheme.isDay), shape)
    scheme.profile == PureGDesignProfile.GLASS_CRISTAL ->
        Modifier.border(
            1.dp,
            if (scheme.isDay) Color.White.copy(alpha = 0.80f) else scheme.onSurface.copy(alpha = 0.35f),
            shape,
        )
    scheme.profile == PureGDesignProfile.NOTHING_GLYPH ->
        Modifier.border(1.dp, scheme.onSurface.copy(alpha = 0.40f), shape)
    else -> Modifier.border(1.dp, scheme.outlineVariant.copy(alpha = 0.65f), shape)
}

/**
 * Arquitetura 1 — **Modo Zen** (`Material Tonal`, `Glass Cristal`, `Nothing Dot`):
 * pílula discreta hora/tempo à esquerda + pílula focável de mensagem à direita.
 */
@Composable
private fun HomeZenTopStrip(
    scheme: PureGVisualScheme,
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
    val bg = homeCardContainerColor(scheme)
    val layoutDirection = LocalLayoutDirection.current
    val isDot = scheme.profile == PureGDesignProfile.NOTHING_DOT
    val isCristal = scheme.profile == PureGDesignProfile.GLASS_CRISTAL

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .background(bg, CircleShape)
                .then(homeCardBorderModifier(scheme, CircleShape))
                .padding(horizontal = 18.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = scheme.displayFont,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                ),
                color = scheme.onSurface,
            )
            Text("·", color = scheme.outline)
            Icon(
                painter = painterResource(id = R.drawable.ic_weather),
                contentDescription = null,
                tint = if (isDot) scheme.error else scheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (isDot) weatherCompact.uppercase() else weatherCompact,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = if (isDot) scheme.labelFont else scheme.bodyFont,
                ),
                color = if (isCristal) scheme.onSurface else scheme.onSurfaceVariant,
                maxLines = 1,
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
 * Arquitetura 2 — **Relógio + Cartão Dinâmico «A Seguir»** (`Material Expressive`, `Glass Prisma`, `Nothing Glyph`).
 */
@Composable
private fun HomeExpressiveTopSection(
    scheme: PureGVisualScheme,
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

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Coluna Esquerda: Relógio + Data/Tempo no estilo exato do perfil
        Box(modifier = Modifier.weight(0.95f)) {
            when (scheme.profile) {
                PureGDesignProfile.MATERIAL_EXPRESSIVE -> {
                    Row(
                        modifier = Modifier.height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .background(scheme.primaryContainer, RoundedCornerShape(16.dp))
                                .padding(horizontal = 26.dp, vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = scheme.displayFont,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 50.sp,
                                ),
                                color = scheme.onPrimaryContainer,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .background(scheme.secondaryContainer, RoundedCornerShape(16.dp))
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = dateText,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = scheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_weather),
                                    contentDescription = null,
                                    tint = scheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = weatherCompact,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                                    color = scheme.onSecondaryContainer,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                PureGDesignProfile.GLASS_PRISMA -> {
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .background(homeCardContainerColor(scheme), shape)
                            .background(prismaNavBrush(scheme.isDay), shape)
                            .border(1.2.dp, prismaGlassBrush(scheme.isDay), shape)
                            .padding(horizontal = 28.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = scheme.displayFont,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold,
                                fontSize = 52.sp,
                            ),
                            color = scheme.onSurface,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_weather),
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "$dateText · $weatherCompact",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                else -> {
                    // NOTHING_GLYPH: anel LED circular Glyph + hora + meta maiúsculas
                    val shape = RoundedCornerShape(16.dp)
                    val trackColor = scheme.outlineVariant
                    val arcColor = scheme.onSurface
                    Row(
                        modifier = Modifier
                            .background(homeCardContainerColor(scheme), shape)
                            .border(1.dp, scheme.onSurface.copy(alpha = 0.40f), shape)
                            .padding(horizontal = 24.dp, vertical = 18.dp),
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
                                    fontSize = 48.sp,
                                    letterSpacing = 1.2.sp,
                                ),
                                color = scheme.onSurface,
                            )
                            Text(
                                text = "${shortDateText.uppercase()} · ${weatherCompact.uppercase()}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Coluna Direita: Cartão Dinâmico «A Seguir» + Pílula de Mensagem Pessoal
        Column(
            modifier = Modifier.weight(1.05f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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

            if (cardMessage != null) {
                HomeCompactMessagePill(
                    message = cardMessage,
                    isRevealed = isMessageRevealed,
                    scheme = scheme,
                    onClick = { onMessageClick(cardMessage) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(messageFocusRequester)
                        .focusProperties {
                            up = upNextFocusRequester
                            if (favoritesFocusRequester != null) {
                                down = favoritesFocusRequester
                            }
                        },
                )
            }
        }
    }
}

@Composable
private fun HomeUpNextDynamicCard(
    scheme: PureGVisualScheme,
    item: WatchNextProgramItem?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val isExpressive = scheme.profile == PureGDesignProfile.MATERIAL_EXPRESSIVE
    val isPrisma = scheme.profile == PureGDesignProfile.GLASS_PRISMA
    val isGlyph = scheme.profile == PureGDesignProfile.NOTHING_GLYPH

    val restingBg = when {
        isExpressive -> scheme.tertiaryContainer
        isPrisma -> homeCardContainerColor(scheme)
        else -> scheme.surfaceDim.copy(alpha = 0.90f)
    }
    val restingFg = when {
        isExpressive -> scheme.onTertiaryContainer
        else -> scheme.onSurface
    }
    val restingSub = when {
        isExpressive -> scheme.onTertiaryContainer.copy(alpha = 0.85f)
        else -> scheme.onSurfaceVariant
    }

    val badgeLabel = if (item != null) {
        val service = item.appLabel.ifBlank { item.packageName }.uppercase()
        val epInfo = listOfNotNull(
            item.seasonNumber?.takeIf { it.isNotBlank() }?.let { "T$it" },
            item.episodeNumber?.takeIf { it.isNotBlank() }?.let { "E$it" },
        ).joinToString(" ")
        val sourceLine = if (epInfo.isNotBlank()) "$service · $epInfo" else service
        if (isGlyph) "GLYPH · $sourceLine" else stringResource(R.string.home_up_next_badge, sourceLine)
    } else {
        stringResource(R.string.home_up_next_empty_title).uppercase()
    }
    val mainTitle = item?.let {
        if (!it.episodeTitle.isNullOrBlank()) "${it.title} — ${it.episodeTitle}" else it.title
    } ?: stringResource(R.string.home_up_next_empty_title)
    val subtitle = if (item != null) {
        stringResource(R.string.home_up_next_resume)
    } else {
        stringResource(R.string.home_up_next_empty_desc)
    }
    val ctaLabel = stringResource(if (item != null) R.string.home_up_next_resume else R.string.home_up_next_open)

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
                Border(BorderStroke(1.2.dp, prismaGlassBrush(scheme.isDay)), shape = shape)
            } else if (isGlyph) {
                Border(BorderStroke(1.dp, scheme.onSurface.copy(alpha = 0.40f)), shape = shape)
            } else {
                Border.None
            },
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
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
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val iconBoxShape = if (isGlyph) CircleShape else RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .then(
                            when {
                                isFocused -> Modifier.background(scheme.itemFocusedText.copy(alpha = 0.16f), iconBoxShape)
                                isExpressive -> Modifier.background(scheme.surfaceContainer, iconBoxShape)
                                isPrisma -> Modifier.background(scheme.primaryContainer.copy(alpha = 0.70f), iconBoxShape)
                                else -> Modifier.border(2.dp, scheme.onSurface, iconBoxShape)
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
                        modifier = Modifier.size(24.dp),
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
                    fontSize = 13.sp,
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
 * Arquitetura 3 — **Trio de Widgets + Dock** (`Material OLED`, `Glass Monocromo`, `Nothing Mono`).
 */
@Composable
private fun HomeTrioTopSection(
    scheme: PureGVisualScheme,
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
    val cardShape = RoundedCornerShape(16.dp)
    val cardBg = homeCardContainerColor(scheme)
    val borderColor = if (isOled) scheme.outlineVariant.copy(alpha = 0.60f) else scheme.outlineVariant
    val layoutDirection = LocalLayoutDirection.current

    val dnsState = uiState.privateDnsState
    val isVpnActive = dnsState.isLocalVpnActive || dnsState.isSystemHostnameActive
    val vpnLabel = stringResource(if (isVpnActive) R.string.home_trio_vpn_active else R.string.home_trio_vpn_inactive)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Cartão 1: HORA & TEMPO
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(cardBg, cardShape)
                .border(1.dp, borderColor, cardShape)
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_trio_clock_weather),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = scheme.labelFont,
                        letterSpacing = 0.9.sp,
                    ),
                    color = if (isOled) scheme.primary else scheme.onSurfaceVariant,
                )
                Icon(
                    painter = painterResource(id = R.drawable.ic_weather),
                    contentDescription = null,
                    tint = if (isOled) scheme.primary else scheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = scheme.displayFont,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                    fontSize = 46.sp,
                ),
                color = scheme.onSurface,
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = if (isMono) dateText.uppercase() else dateText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = if (isMono) scheme.labelFont else scheme.bodyFont,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isMono) weatherCompact.uppercase() else weatherCompact,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = if (isMono) scheme.labelFont else scheme.bodyFont,
                        fontSize = 12.sp,
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Cartão 2: MENSAGENS + VPN (focável quando há mensagem!)
        var msgFocused by remember { mutableStateOf(false) }
        val messageWrapperModifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .then(
                if (cardMessage != null && topRightCardFocusRequester != null) {
                    Modifier.focusRequester(topRightCardFocusRequester)
                } else {
                    Modifier
                },
            )
            .then(
                if (cardMessage != null) {
                    Modifier.focusProperties {
                        if (topBarFocusRequester != null) {
                            up = topBarFocusRequester
                            applyHorizontalFocus(layoutDirection = layoutDirection, start = topBarFocusRequester)
                        }
                        if (favoritesFocusRequester != null) {
                            down = favoritesFocusRequester
                        }
                    }
                } else {
                    Modifier
                },
            )

        if (cardMessage != null) {
            Surface(
                onClick = { onMessageClick(cardMessage) },
                modifier = messageWrapperModifier.onFocusChanged { msgFocused = it.isFocused },
                shape = ClickableSurfaceDefaults.shape(shape = cardShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = cardBg,
                    contentColor = scheme.onSurface,
                    focusedContainerColor = scheme.itemFocusedBg,
                    focusedContentColor = scheme.itemFocusedText,
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border(BorderStroke(1.dp, borderColor), shape = cardShape),
                    focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
            ) {
                TrioMessageCardContent(
                    scheme = scheme,
                    isOled = isOled,
                    isMono = isMono,
                    isFocused = msgFocused,
                    messageText = if (isMessageRevealed) cardMessage.messageText else cardMessage.promptText,
                    actionLabel = stringResource(R.string.personal_message_tap_to_reveal),
                    vpnLabel = vpnLabel,
                    isVpnActive = isVpnActive,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            Box(
                modifier = messageWrapperModifier
                    .background(cardBg, cardShape)
                    .border(1.dp, borderColor, cardShape),
            ) {
                TrioMessageCardContent(
                    scheme = scheme,
                    isOled = isOled,
                    isMono = isMono,
                    isFocused = false,
                    messageText = stringResource(R.string.home_trio_messages_empty),
                    actionLabel = "",
                    vpnLabel = vpnLabel,
                    isVpnActive = isVpnActive,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Cartão 3: A TOCAR / REDE
        val nowPlaying = uiState.nowPlaying
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(cardBg, cardShape)
                .border(1.dp, borderColor, cardShape)
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            val headerTitle = if (nowPlaying != null) {
                val appName = nowPlaying.appLabel.ifBlank { stringResource(R.string.home_now_playing_title) }
                "${appName.uppercase()} · ${stringResource(R.string.home_now_playing_title).uppercase()}"
            } else {
                stringResource(R.string.home_now_playing_title).uppercase()
            }
            val mediaAccent = if (isOled) scheme.success else scheme.onSurface

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = scheme.labelFont,
                        letterSpacing = 0.8.sp,
                    ),
                    color = if (isOled) scheme.success else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    painter = painterResource(id = R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = mediaAccent,
                    modifier = Modifier.size(18.dp),
                )
            }

            if (nowPlaying != null) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = nowPlaying.title.ifBlank { stringResource(R.string.home_now_playing_title) },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = scheme.headlineFont,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val artistOrApp = nowPlaying.artist.takeIf { it.isNotBlank() } ?: nowPlaying.appLabel
                    if (artistOrApp.isNotBlank()) {
                        Text(
                            text = artistOrApp,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerHighest),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(if (nowPlaying.isPlaying) 0.68f else 0.25f)
                            .clip(CircleShape)
                            .background(mediaAccent),
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.settings_private_dns_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = scheme.headlineFont,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val hostLabel = dnsState.activeLocalVpnHostname
                        ?: dnsState.systemSpecifier
                        ?: dnsState.effectiveHostname
                        ?: vpnLabel
                    Text(
                        text = hostLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = if (isMono) scheme.labelFont else scheme.bodyFont,
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = vpnLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                    color = if (isOled && isVpnActive) scheme.success else scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TrioMessageCardContent(
    scheme: PureGVisualScheme,
    isOled: Boolean,
    isMono: Boolean,
    isFocused: Boolean,
    messageText: String,
    actionLabel: String,
    vpnLabel: String,
    isVpnActive: Boolean,
    modifier: Modifier = Modifier,
) {
    val fg = if (isFocused) scheme.itemFocusedText else scheme.onSurface
    val sub = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.85f) else scheme.onSurfaceVariant

    Column(
        modifier = modifier.padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.home_trio_messages),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = scheme.labelFont,
                    letterSpacing = 0.9.sp,
                ),
                color = when {
                    isFocused -> fg
                    isOled -> scheme.secondary
                    else -> sub
                },
            )
            if (isMono) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(fg, CircleShape),
                )
            } else {
                Icon(
                    painter = painterResource(id = R.drawable.ic_message_envelope),
                    contentDescription = null,
                    tint = when {
                        isFocused -> fg
                        isOled -> scheme.secondary
                        else -> fg
                    },
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Text(
            text = messageText,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = scheme.headlineFont,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = fg,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(if (isFocused) fg.copy(alpha = 0.30f) else scheme.outlineVariant.copy(alpha = 0.50f)),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isMono) actionLabel.uppercase() else actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                    color = when {
                        isFocused -> fg
                        isOled -> scheme.primary
                        else -> fg
                    },
                )
                Text(
                    text = if (isMono) vpnLabel.uppercase() else vpnLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                    color = when {
                        isFocused -> fg
                        isOled && isVpnActive -> scheme.success
                        else -> sub
                    },
                )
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
    val shape = CircleShape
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
                Border(BorderStroke(1.2.dp, prismaGlassBrush(scheme.isDay)), shape = shape)
            } else {
                Border(BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)), shape = shape)
            },
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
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
    // Marca discreta quando os dados são antigos ou a cidade é só a reserva offline.
    val suffix = when {
        state.isFallbackCity -> " · " + stringResource(R.string.weather_fallback_city)
        state.isStale -> " · " + stringResource(R.string.weather_stale)
        else -> ""
    }
    return "$temp°C $condition$suffix"
}

/**
 * Prateleira de Aplicações Favoritas na HomeScreen adaptada às 3 arquiteturas Stitch.
 */
@Composable
private fun HomeFavoritesShelf(
    archetype: HomeArchetype,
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

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (archetype == HomeArchetype.TRIO_DOCK) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (archetype != HomeArchetype.TRIO_DOCK || moveMode != null) {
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
                        fontSize = if (isNothing) 13.sp else 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = if (isNothing) 0.9.sp else 0.sp,
                    ),
                    color = if (scheme.isDay || archetype == HomeArchetype.CLOCK_PLUS_DYNAMIC) {
                        scheme.onSurface
                    } else {
                        Color.White
                    },
                )

                if (moveMode != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.apps_move_mode_banner, moveMode.label),
                            style = MaterialTheme.typography.bodyMedium,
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
                } else {
                    val hintRes = if (archetype == HomeArchetype.ZEN) {
                        R.string.home_favorites_zen_hint
                    } else {
                        R.string.home_favorites_hint
                    }
                    Text(
                        text = if (isNothing) stringResource(hintRes).uppercase() else stringResource(hintRes),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = if (isNothing) scheme.labelFont else scheme.bodyFont,
                            fontSize = 12.sp,
                        ),
                        color = if (scheme.isDay || archetype == HomeArchetype.CLOCK_PLUS_DYNAMIC) {
                            scheme.onSurfaceVariant
                        } else {
                            Color.White.copy(alpha = 0.78f)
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
                modifier = Modifier
                    .padding(horizontal = 48.dp)
                    .then(
                        if (firstFavoriteFocusRequester != null) {
                            Modifier.focusRequester(firstFavoriteFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                    .then(
                        if (emptyUpTarget != null) {
                            Modifier.focusProperties { up = emptyUpTarget }
                        } else {
                            Modifier
                        },
                    ),
            )
        } else {
            val isDock = archetype == HomeArchetype.TRIO_DOCK
            val hasShelfTray = isDock || scheme.profile.isGlass || scheme.isDay
            // Safe area TV padrão (48.dp H / 27.dp V): a tray não pode encostar às bordas
            // (overscan + escala de foco cortavam o primeiro/último ícone).
            val rowHorizontalPadding = 48.dp

            val favoritesRow: @Composable () -> Unit = {
                LazyRow(
                    state = favoritesRowState,
                    modifier = if (isDock) Modifier else Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = rowHorizontalPadding, vertical = 27.dp),
                    horizontalArrangement = Arrangement.spacedBy(iconMetrics.rowSpacing),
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
                            labelColorOverride = if (hasShelfTray) scheme.onSurface else Color.White,
                            focusedLabelColorOverride = if (hasShelfTray) scheme.onSurface else Color.White,
                            surfaceModifier = Modifier
                                .then(
                                    if (index == firstVisibleFavoriteIndex && firstFavoriteFocusRequester != null) {
                                        Modifier.focusRequester(firstFavoriteFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                )
                                .then(
                                    if (upTarget != null) {
                                        Modifier.focusProperties { up = upTarget }
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    }
                }
            }

            if (hasShelfTray) {
                val trayShape = when {
                    isDock && scheme.profile != PureGDesignProfile.MATERIAL_OLED -> CircleShape
                    isDock -> RoundedCornerShape(18.dp)
                    else -> RoundedCornerShape(scheme.cardRadius)
                }
                val trayContainer = homeCardContainerColor(scheme)
                val trayBorder = if (scheme.profile == PureGDesignProfile.GLASS_PRISMA) {
                    Border(BorderStroke(1.2.dp, prismaGlassBrush(scheme.isDay)), shape = trayShape)
                } else {
                    Border(BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.65f)), shape = trayShape)
                }
                Surface(
                    modifier = Modifier
                        .padding(horizontal = 48.dp)
                        .then(if (isDock) Modifier.widthIn(max = 860.dp) else Modifier.fillMaxWidth()),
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
