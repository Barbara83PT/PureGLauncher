package io.pureg.launcher.ui.screens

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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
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
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.AppIconMetrics
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.personalmessage.ResolvedPersonalMessage
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.weather.MoonPhaseCalculator
import io.pureg.launcher.feature.weather.MoonWeatherInfo
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.AppTileSource
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.MoonPhaseIcon
import io.pureg.launcher.ui.components.PersonalMessageReaderDialog
import io.pureg.launcher.ui.components.PureGAppIconCard
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.SelectFavoritesDialog
import io.pureg.launcher.ui.components.WeatherConditionIcon
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.horizontalFadingEdges
import io.pureg.launcher.ui.theme.LocalClockTickMillisFlow
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.themes.glass.GlassHomeClockBlock
import io.pureg.launcher.ui.themes.glass.GlassHomeDock
import io.pureg.launcher.ui.themes.material.MaterialHomeFavoritesShelf
import io.pureg.launcher.ui.themes.material.resolveMaterialAppLabelStyle
import io.pureg.launcher.ui.themes.nothing.NothingFavoritesHeader
import io.pureg.launcher.ui.themes.nothing.NothingHomeHero
import io.pureg.launcher.ui.theme.PureGVisualScheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal object HomeFavoritesFocusPolicy {
    fun shouldRestoreAfterFavoritesChange(
        previousPackages: Set<String>,
        currentPackages: Set<String>,
    ): Boolean = previousPackages.isNotEmpty() && !currentPackages.containsAll(previousPackages)

    fun resolveRestorePackage(
        lastFocusedPackage: String?,
        favoritePackages: List<String>,
    ): String? = when {
        favoritePackages.isEmpty() -> null
        lastFocusedPackage != null && lastFocusedPackage in favoritePackages -> lastFocusedPackage
        else -> favoritePackages.first()
    }
}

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
    onOpenWeatherForecast: () -> Unit = {},
    modifier: Modifier = Modifier,
    topBarFocusRequester: FocusRequester? = null,
    firstFavoriteFocusRequester: FocusRequester? = null,
    restoreFavoriteFocusRequester: FocusRequester? = null,
    topRightCardFocusRequester: FocusRequester? = null,
    weatherFocusRequester: FocusRequester? = null,
    onModalOverlayChanged: (Boolean) -> Unit = {},
) {
    val moveMode = uiState.moveModeState?.takeIf { it.source == AppTileSource.HOME_FAVORITES }
    val personalMessageState = uiState.personalMessageState
    val favoritesRowState = rememberLazyListState()
    var lastFocusedFavoritePackage by remember { mutableStateOf<String?>(null) }
    val manageFavoritesFocusRequester = remember { FocusRequester() }
    val effectiveRestoreFavoriteRequester = restoreFavoriteFocusRequester ?: firstFavoriteFocusRequester
    // Dono do requester de descida da TopBar: PRIMEIRO item visível (não o índice 0).
    val firstVisibleFavoriteIndex by remember(favoritesRowState) {
        derivedStateOf { favoritesRowState.firstVisibleItemIndex }
    }
    var readerDialogMessage by remember { mutableStateOf<ResolvedPersonalMessage?>(null) }
    var showSelectFavoritesDialog by remember { mutableStateOf(false) }
    val homeEnteredUptimeMs = remember { android.os.SystemClock.uptimeMillis() }
    val safeOpenFavoritesManager: () -> Unit = {
        val elapsed = android.os.SystemClock.uptimeMillis() - homeEnteredUptimeMs
        if (elapsed >= 350L) {
            showSelectFavoritesDialog = true
        }
    }
    val hasLocalModal = readerDialogMessage != null || showSelectFavoritesDialog
    LaunchedEffect(hasLocalModal) {
        onModalOverlayChanged(hasLocalModal)
    }
    DisposableEffect(Unit) {
        onDispose { onModalOverlayChanged(false) }
    }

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
    val resolvedWeatherFocusRequester = weatherFocusRequester ?: remember { FocusRequester() }
    var previousFavoritePackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var materialInitialFavFocusDone by remember { mutableStateOf(false) }

    // Material (ideia3), Glass (ideia2) e Nothing (ideia3): foco inicial direto na 1.ª app favorita ao abrir o Início.
    LaunchedEffect(scheme.profile, uiState.isFavoritesLoaded, uiState.favoriteApps.size, hasLocalModal) {
        if ((scheme.profile.isMaterial || scheme.profile.isGlass || scheme.profile.isNothing) && !materialInitialFavFocusDone && uiState.isFavoritesLoaded && !hasLocalModal) {
            withFrameNanos { }
            val target = if (uiState.favoriteApps.isNotEmpty() && firstFavoriteFocusRequester != null) {
                firstFavoriteFocusRequester
            } else {
                resolvedWeatherFocusRequester
            }
            if (runCatching { target.requestFocus() }.isSuccess) {
                materialInitialFavFocusDone = true
            }
        }
    }

    LaunchedEffect(uiState.favoriteApps) {
        val currentPackages = uiState.favoriteApps.map { it.packageName }.toSet()
        if (HomeFavoritesFocusPolicy.shouldRestoreAfterFavoritesChange(
                previousPackages = previousFavoritePackages,
                currentPackages = currentPackages,
            )
        ) {
            withFrameNanos { }
            val fallbackTarget = if (currentPackages.isEmpty()) {
                resolvedWeatherFocusRequester
            } else {
                firstFavoriteFocusRequester ?: resolvedWeatherFocusRequester
            }
            runCatching { fallbackTarget.requestFocus() }
        }
        previousFavoritePackages = currentPackages
    }

    val hasDynamicScene = uiState.dynamicWallpaperUiState.isEnabled && uiState.dynamicWallpaperUiState.scene != null
    val materialLabelStyle = if (scheme.profile.isMaterial) {
        resolveMaterialAppLabelStyle(
            isDay = scheme.isDay,
            hasDynamicScene = hasDynamicScene,
            schemeOnSurface = scheme.onSurface,
            dynamicWallpaper = uiState.dynamicWallpaperUiState,
        )
    } else {
        null
    }
    val useDarkMaterialDayScrim = materialLabelStyle != null &&
        scheme.isDay &&
        hasDynamicScene &&
        !materialLabelStyle.useLightPill
    val bottomDockScrimAlpha = when {
        scheme.profile.isGlass && scheme.isDay -> 0.14f
        useDarkMaterialDayScrim -> 0.34f
        hasDynamicScene -> if (scheme.isDay) 0.36f else 0.78f
        !scheme.isDay -> 0.65f
        else -> 0f
    }
    val bottomDockScrimColor = when {
        useDarkMaterialDayScrim -> Color(0xFF090C11)
        scheme.isDay && !hasDynamicScene -> scheme.surface
        else -> scheme.readabilityScrim
    }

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
                .padding(top = 8.dp, bottom = 27.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            val handleTopMessageClick: (ResolvedPersonalMessage) -> Unit = { msg ->
                readerDialogMessage = msg
                if (!personalMessageState.isRevealed) {
                    onRevealPersonalMessage(msg.signature)
                }
            }
            if (scheme.profile.isMaterial) {
                // Material (ideia3 · Essencial Inline): Mensagem Diária no canto superior-direito
                // por baixo dos ícones da TopBar (fiel ao simulador), deixando 100% da largura
                // acima da doca livre para a linha inline (Hora · Data · Tempo completo · Lua completa).
                if (cardMessage != null) {
                    val layoutDir = LocalLayoutDirection.current
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 48.dp, vertical = 6.dp),
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        HomeCompactMessagePill(
                            message = cardMessage,
                            isRevealed = personalMessageState.isRevealed,
                            scheme = scheme,
                            onClick = { handleTopMessageClick(cardMessage) },
                            modifier = Modifier
                                .widthIn(max = 420.dp)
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
                                    }
                                    applyHorizontalFocus(
                                        layoutDirection = layoutDir,
                                        start = resolvedWeatherFocusRequester,
                                        end = FocusRequester.Cancel,
                                    )
                                    down = resolvedWeatherFocusRequester
                                },
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                HomeTopHeader(
                    uiState = uiState,
                    hasDynamicScene = hasDynamicScene,
                    cardMessage = cardMessage,
                    showInlineMessagePill = false,
                    isMessageRevealed = personalMessageState.isRevealed,
                    onRevealPersonalMessage = onRevealPersonalMessage,
                    onOpenMessageReader = { message -> readerDialogMessage = message },
                    onDateChanged = onPersonalMessageDateChanged,
                    onOpenWeatherForecast = onOpenWeatherForecast,
                    topBarFocusRequester = topBarFocusRequester,
                    favoritesFocusRequester = firstFavoriteFocusRequester,
                    topRightCardFocusRequester = topRightCardFocusRequester,
                    weatherFocusRequester = resolvedWeatherFocusRequester,
                    modifier = Modifier
                        .semantics { testTag = "home_top_header" }
                        .padding(horizontal = 48.dp, vertical = 10.dp),
                )
            } else if (scheme.profile.isGlass) {
                // Glass (ideia2 · Cinema Horizontal): Mensagem Diária compacta no topo-direito abaixo da
                // TopBar, deixando 100% da largura acima da doca livre para Hora · Data · Tempo · Lua.
                if (cardMessage != null) {
                    val layoutDir = LocalLayoutDirection.current
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 48.dp, vertical = 6.dp),
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        HomeCompactMessagePill(
                            message = cardMessage,
                            isRevealed = personalMessageState.isRevealed,
                            scheme = scheme,
                            onClick = { handleTopMessageClick(cardMessage) },
                            modifier = Modifier
                                .widthIn(max = 420.dp)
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
                                    }
                                    applyHorizontalFocus(
                                        layoutDirection = layoutDir,
                                        start = resolvedWeatherFocusRequester,
                                        end = FocusRequester.Cancel,
                                    )
                                    down = resolvedWeatherFocusRequester
                                },
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                HomeTopHeader(
                    uiState = uiState,
                    hasDynamicScene = hasDynamicScene,
                    cardMessage = cardMessage,
                    showInlineMessagePill = false,
                    isMessageRevealed = personalMessageState.isRevealed,
                    onRevealPersonalMessage = onRevealPersonalMessage,
                    onOpenMessageReader = { message -> readerDialogMessage = message },
                    onDateChanged = onPersonalMessageDateChanged,
                    onOpenWeatherForecast = onOpenWeatherForecast,
                    topBarFocusRequester = topBarFocusRequester,
                    favoritesFocusRequester = firstFavoriteFocusRequester,
                    topRightCardFocusRequester = topRightCardFocusRequester,
                    weatherFocusRequester = resolvedWeatherFocusRequester,
                    modifier = Modifier
                        .semantics { testTag = "home_top_header" }
                        .padding(horizontal = 48.dp, vertical = 10.dp),
                )
            } else {
                // Nothing (ideia3 · Sinal Zero): Mensagem Diária no canto superior direito abaixo da
                // TopBar, deixando 100% da largura livre para o relógio + data · tempo completo · Lua %.
                if (cardMessage != null) {
                    val layoutDir = LocalLayoutDirection.current
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 48.dp, vertical = 6.dp),
                        contentAlignment = Alignment.TopEnd,
                    ) {
                        HomeCompactMessagePill(
                            message = cardMessage,
                            isRevealed = personalMessageState.isRevealed,
                            scheme = scheme,
                            onClick = { handleTopMessageClick(cardMessage) },
                            modifier = Modifier
                                .widthIn(max = 420.dp)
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
                                    }
                                    applyHorizontalFocus(
                                        layoutDirection = layoutDir,
                                        start = resolvedWeatherFocusRequester,
                                        end = FocusRequester.Cancel,
                                    )
                                    down = resolvedWeatherFocusRequester
                                },
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                HomeTopHeader(
                    uiState = uiState,
                    hasDynamicScene = hasDynamicScene,
                    cardMessage = cardMessage,
                    showInlineMessagePill = false,
                    isMessageRevealed = personalMessageState.isRevealed,
                    onRevealPersonalMessage = onRevealPersonalMessage,
                    onOpenMessageReader = { message -> readerDialogMessage = message },
                    onDateChanged = onPersonalMessageDateChanged,
                    onOpenWeatherForecast = onOpenWeatherForecast,
                    topBarFocusRequester = topBarFocusRequester,
                    favoritesFocusRequester = firstFavoriteFocusRequester,
                    topRightCardFocusRequester = topRightCardFocusRequester,
                    weatherFocusRequester = resolvedWeatherFocusRequester,
                    modifier = Modifier
                        .semantics { testTag = "home_top_header" }
                        .padding(horizontal = 48.dp, vertical = 8.dp),
                )
            }

            if (scheme.profile.isMaterial) {
                MaterialHomeFavoritesShelf(
                    hasDynamicScene = hasDynamicScene,
                    favoriteApps = uiState.favoriteApps,
                    isFavoritesLoaded = uiState.isFavoritesLoaded,
                    iconMetrics = uiState.appIconMetrics,
                    showLabels = uiState.showHomeAppLabels,
                    moveMode = moveMode,
                    favoritesRowState = favoritesRowState,
                    firstVisibleFavoriteIndex = firstVisibleFavoriteIndex,
                    onLaunchApp = onLaunchApp,
                    onOpenAppMenu = { app ->
                        lastFocusedFavoritePackage = app.packageName
                        onOpenAppMenu(app)
                    },
                    onMoveFavoriteDelta = onMoveFavoriteDelta,
                    onFinishMoveMode = onFinishMoveMode,
                    onBrowseApps = safeOpenFavoritesManager,
                    dynamicWallpaper = uiState.dynamicWallpaperUiState,
                    topBarFocusRequester = topBarFocusRequester,
                    firstFavoriteFocusRequester = firstFavoriteFocusRequester,
                    restoreFavoriteFocusRequester = effectiveRestoreFavoriteRequester,
                    restoreFavoritePackage = HomeFavoritesFocusPolicy.resolveRestorePackage(
                        lastFocusedPackage = lastFocusedFavoritePackage,
                        favoritePackages = uiState.favoriteApps.map { it.packageName },
                    ),
                    manageFavoritesFocusRequester = manageFavoritesFocusRequester,
                    onFavoriteFocused = { pkg -> lastFocusedFavoritePackage = pkg },
                    topRightCardFocusRequester = topRightCardFocusRequester,
                    weatherFocusRequester = resolvedWeatherFocusRequester,
                    hasTopRightCard = hasTopRightFocusableCard,
                    modifier = Modifier.semantics { testTag = "home_favorites_shelf" },
                )
            } else if (scheme.profile.isGlass) {
                GlassHomeDock(
                    favoriteApps = uiState.favoriteApps,
                    isFavoritesLoaded = uiState.isFavoritesLoaded,
                    iconMetrics = uiState.appIconMetrics,
                    showLabels = uiState.showHomeAppLabels,
                    moveMode = moveMode,
                    favoritesRowState = favoritesRowState,
                    firstVisibleFavoriteIndex = firstVisibleFavoriteIndex,
                    onLaunchApp = onLaunchApp,
                    onOpenAppMenu = { app ->
                        lastFocusedFavoritePackage = app.packageName
                        onOpenAppMenu(app)
                    },
                    onMoveFavoriteDelta = onMoveFavoriteDelta,
                    onFinishMoveMode = onFinishMoveMode,
                    onBrowseApps = safeOpenFavoritesManager,
                    topBarFocusRequester = topBarFocusRequester,
                    firstFavoriteFocusRequester = firstFavoriteFocusRequester,
                    restoreFavoriteFocusRequester = effectiveRestoreFavoriteRequester,
                    restoreFavoritePackage = HomeFavoritesFocusPolicy.resolveRestorePackage(
                        lastFocusedPackage = lastFocusedFavoritePackage,
                        favoritePackages = uiState.favoriteApps.map { it.packageName },
                    ),
                    manageFavoritesFocusRequester = manageFavoritesFocusRequester,
                    onFavoriteFocused = { pkg -> lastFocusedFavoritePackage = pkg },
                    topRightCardFocusRequester = topRightCardFocusRequester,
                    weatherFocusRequester = resolvedWeatherFocusRequester,
                    hasTopRightCard = hasTopRightFocusableCard,
                    modifier = Modifier.semantics { testTag = "home_favorites_shelf" },
                )
            } else {
                HomeFavoritesShelf(
                    hasDynamicScene = hasDynamicScene,
                    favoriteApps = uiState.favoriteApps,
                    isFavoritesLoaded = uiState.isFavoritesLoaded,
                    iconMetrics = uiState.appIconMetrics,
                    showLabels = uiState.showHomeAppLabels,
                    moveMode = moveMode,
                    favoritesRowState = favoritesRowState,
                    firstVisibleFavoriteIndex = firstVisibleFavoriteIndex,
                    onLaunchApp = onLaunchApp,
                    onOpenAppMenu = { app ->
                        lastFocusedFavoritePackage = app.packageName
                        onOpenAppMenu(app)
                    },
                    onMoveFavoriteDelta = onMoveFavoriteDelta,
                    onFinishMoveMode = onFinishMoveMode,
                    onBrowseApps = safeOpenFavoritesManager,
                    topBarFocusRequester = topBarFocusRequester,
                    firstFavoriteFocusRequester = firstFavoriteFocusRequester,
                    restoreFavoriteFocusRequester = effectiveRestoreFavoriteRequester,
                    restoreFavoritePackage = HomeFavoritesFocusPolicy.resolveRestorePackage(
                        lastFocusedPackage = lastFocusedFavoritePackage,
                        favoritePackages = uiState.favoriteApps.map { it.packageName },
                    ),
                    manageFavoritesFocusRequester = manageFavoritesFocusRequester,
                    onFavoriteFocused = { pkg -> lastFocusedFavoritePackage = pkg },
                    topRightCardFocusRequester = topRightCardFocusRequester,
                    weatherFocusRequester = resolvedWeatherFocusRequester,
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
                onClosedFocusRequester = topRightCardFocusRequester ?: firstFavoriteFocusRequester,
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
                onClosedFocusRequester = if (uiState.favoriteApps.isNotEmpty()) {
                    manageFavoritesFocusRequester
                } else {
                    firstFavoriteFocusRequester
                },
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
    onOpenWeatherForecast: () -> Unit,
    modifier: Modifier = Modifier,
    showInlineMessagePill: Boolean = true,
    topBarFocusRequester: FocusRequester? = null,
    favoritesFocusRequester: FocusRequester? = null,
    topRightCardFocusRequester: FocusRequester? = null,
    weatherFocusRequester: FocusRequester? = null,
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
    val dateLine = remember(currentDate, locale) {
        currentDate.format(DateTimeFormatter.ofPattern("EEEE · d MMM", locale))
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }
    val weatherCompact = formatWeatherCompact(uiState.weatherState)
    val moonInfo = remember(
        clockTickMillis / 600_000L,
        uiState.weatherState.isConfigured,
        uiState.weatherState.condition,
        uiState.weatherState.cloudCoverPercent,
    ) {
        if (!uiState.weatherState.isConfigured) {
            null
        } else {
            MoonPhaseCalculator.calculate(
                epochMillisUtc = clockTickMillis,
                condition = uiState.weatherState.condition,
                cloudCoverPercent = uiState.weatherState.cloudCoverPercent,
            )
        }
    }

    val handleMessageClick: (ResolvedPersonalMessage) -> Unit = { msg ->
        onOpenMessageReader(msg)
        if (!isMessageRevealed) {
            onRevealPersonalMessage(msg.signature)
        }
    }

    HomeZenTopStrip(
        scheme = scheme,
        hasDynamicScene = hasDynamicScene,
        timeText = timeText,
        dateLine = dateLine,
        uiState = uiState,
        weatherCompact = weatherCompact,
        moonInfo = moonInfo,
        cardMessage = cardMessage,
        showInlineMessagePill = showInlineMessagePill,
        isMessageRevealed = isMessageRevealed,
        onMessageClick = handleMessageClick,
        onOpenWeatherForecast = onOpenWeatherForecast,
        topBarFocusRequester = topBarFocusRequester,
        favoritesFocusRequester = favoritesFocusRequester,
        topRightCardFocusRequester = topRightCardFocusRequester,
        weatherFocusRequester = weatherFocusRequester,
        modifier = modifier,
    )
}

private fun homeCardContainerColor(scheme: PureGVisualScheme): Color = when {
    scheme.profile.isGlass -> scheme.hudSurface
    scheme.profile.isNothing && scheme.isDay -> scheme.surfaceContainerLow.copy(alpha = 0.74f)
    scheme.profile.isNothing -> scheme.surfaceContainerLow.copy(alpha = 0.86f)
    else -> scheme.cardSurface.copy(alpha = if (scheme.isDay) 0.90f else 0.82f)
}

private fun homeFloatingInkColors(
    scheme: PureGVisualScheme,
    hasDynamicScene: Boolean,
): Triple<Color, Color, androidx.compose.ui.graphics.Shadow?> = if (hasDynamicScene) {
    Triple(
        scheme.wallpaperText,
        scheme.wallpaperTextMuted,
        scheme.wallpaperTextShadow,
    )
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
    dateLine: String,
    uiState: LauncherUiState,
    weatherCompact: String,
    moonInfo: MoonWeatherInfo?,
    cardMessage: ResolvedPersonalMessage?,
    isMessageRevealed: Boolean,
    onMessageClick: (ResolvedPersonalMessage) -> Unit,
    onOpenWeatherForecast: () -> Unit,
    topBarFocusRequester: FocusRequester?,
    favoritesFocusRequester: FocusRequester?,
    topRightCardFocusRequester: FocusRequester?,
    weatherFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
    showInlineMessagePill: Boolean = true,
) {
    val layoutDirection = LocalLayoutDirection.current
    val isDot = scheme.profile == PureGDesignProfile.NOTHING_DOT
    val isGlass = scheme.profile == PureGDesignProfile.GLASS_CRISTAL
    val (fg, sub, shadow) = homeFloatingInkColors(scheme, hasDynamicScene)
    val resolvedWeatherFocusRequester = weatherFocusRequester ?: remember { FocusRequester() }
    val weatherClockFocusModifier = Modifier
        .focusRequester(resolvedWeatherFocusRequester)
        .focusProperties {
            if (!showInlineMessagePill && cardMessage != null && topRightCardFocusRequester != null) {
                up = topRightCardFocusRequester
            } else if (topBarFocusRequester != null) {
                up = topBarFocusRequester
            }
            if (uiState.isFavoritesLoaded && favoritesFocusRequester != null) {
                down = favoritesFocusRequester
            } else if (!uiState.isFavoritesLoaded) {
                down = FocusRequester.Cancel
            }
            if (cardMessage != null && topRightCardFocusRequester != null) {
                applyHorizontalFocus(
                    layoutDirection = layoutDirection,
                    start = FocusRequester.Cancel,
                    end = topRightCardFocusRequester,
                )
            } else {
                applyHorizontalFocus(
                    layoutDirection = layoutDirection,
                    start = FocusRequester.Cancel,
                    end = FocusRequester.Cancel,
                )
            }
        }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = if (isGlass) Alignment.Bottom else Alignment.Top,
    ) {
        if (isGlass) {
            // Lote 1 — Stitch Glass: relógio hero 48.sp + pílula de meteorologia por baixo (empilhados).
            GlassHomeClockBlock(
                timeText = timeText,
                dateLine = dateLine,
                weatherCompact = weatherCompact,
                weatherCondition = uiState.weatherState.condition,
                weatherIsNight = uiState.weatherState.isNight,
                moonInfo = moonInfo,
                inkColor = fg,
                textShadow = shadow,
                onClick = onOpenWeatherForecast,
                modifier = weatherClockFocusModifier,
            )
        } else if (isDot) {
            // Lote 1 — Stitch Nothing: herói modular (relógio dot-matrix + módulos bento com dados reais).
            NothingHomeHero(
                timeText = timeText,
                dateLine = dateLine,
                weatherState = uiState.weatherState,
                moonInfo = moonInfo,
                ink = fg,
                inkSecondary = sub,
                inkShadow = shadow,
                moduleContainer = homeCardContainerColor(scheme),
                onWeatherClick = onOpenWeatherForecast,
                weatherModifier = weatherClockFocusModifier,
            )
        } else {
            // Material (ideia3 · Essencial Inline): relógio, data, temperatura/condição e fase da Lua
            // completos numa só linha acima da doca (100% da largura livre, sem truncar nem pontos órfãos).
            val ultraLight = LocalPerformanceProfile.current.ultraLightActive
            val clockShape = RoundedCornerShape(18.dp)
            var isClockFocused by remember { mutableStateOf(false) }
            val clockFocusedBg = when {
                hasDynamicScene -> scheme.scrim.copy(alpha = 0.42f)
                else -> scheme.itemFocusedBg
            }
            val clockFg = when {
                isClockFocused && !hasDynamicScene -> scheme.itemFocusedText
                else -> fg
            }
            val clockSub = when {
                isClockFocused && !hasDynamicScene -> scheme.itemFocusedText.copy(alpha = 0.85f)
                else -> sub
            }
            val softClockShadow = if (hasDynamicScene) {
                androidx.compose.ui.graphics.Shadow(
                    color = Color(0x52080B14),
                    offset = androidx.compose.ui.geometry.Offset(0f, 1f),
                    blurRadius = 5f,
                )
            } else {
                null
            }
            val clockShadow = when {
                isClockFocused && !hasDynamicScene -> null
                else -> softClockShadow
            }
            val weatherLabelClean = weatherCompact.trim()
            val moonPhaseLabel = moonInfo?.let { stringResource(it.phase.labelRes).trim() }
            Surface(
                onClick = onOpenWeatherForecast,
                modifier = weatherClockFocusModifier
                    .wrapContentWidth(Alignment.Start)
                    .onFocusChanged { isClockFocused = it.isFocused },
                shape = ClickableSurfaceDefaults.shape(shape = clockShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Color.Transparent,
                    contentColor = clockFg,
                    focusedContainerColor = clockFocusedBg,
                    focusedContentColor = clockFg,
                    pressedContainerColor = clockFocusedBg,
                    pressedContentColor = clockFg,
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border.None,
                    focusedBorder = Border(
                        BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                        shape = clockShape,
                    ),
                ),
                scale = ClickableSurfaceDefaults.scale(
                    focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .wrapContentWidth(Alignment.Start)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = scheme.displayFont,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            fontSize = 46.sp,
                            lineHeight = 50.sp,
                            letterSpacing = (-0.8).sp,
                            shadow = clockShadow,
                        ),
                        color = clockFg,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (dateLine.isNotBlank()) {
                            Text(
                                text = dateLine,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    shadow = clockShadow,
                                ),
                                color = clockSub,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        if (weatherLabelClean.isNotBlank()) {
                            if (dateLine.isNotBlank()) {
                                Text(
                                    text = "·",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = scheme.bodyFont,
                                        fontSize = 16.sp,
                                        shadow = clockShadow,
                                    ),
                                    color = clockSub.copy(alpha = 0.72f),
                                    maxLines = 1,
                                )
                            }
                            WeatherConditionIcon(
                                condition = uiState.weatherState.condition,
                                isNight = uiState.weatherState.isNight,
                                tint = when {
                                    isClockFocused && !hasDynamicScene -> scheme.itemFocusedText
                                    hasDynamicScene -> fg
                                    else -> scheme.primary
                                },
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = weatherLabelClean,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    shadow = clockShadow,
                                ),
                                color = clockSub,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        if (moonInfo != null && !moonPhaseLabel.isNullOrBlank()) {
                            if (dateLine.isNotBlank() || weatherLabelClean.isNotBlank()) {
                                Text(
                                    text = "·",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = scheme.bodyFont,
                                        fontSize = 16.sp,
                                        shadow = clockShadow,
                                    ),
                                    color = clockSub.copy(alpha = 0.72f),
                                    maxLines = 1,
                                )
                            }
                            MoonPhaseIcon(
                                phase = moonInfo.phase,
                                tint = clockSub,
                                isObscuredByClouds = moonInfo.isObscuredByClouds,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "$moonPhaseLabel ${moonInfo.illuminationPercent}%",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                    shadow = clockShadow,
                                ),
                                color = clockSub.copy(alpha = 0.90f),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        if (showInlineMessagePill && cardMessage != null) {
            HomeCompactMessagePill(
                message = cardMessage,
                isRevealed = isMessageRevealed,
                scheme = scheme,
                onClick = { onMessageClick(cardMessage) },
                modifier = Modifier
                    .widthIn(max = 420.dp)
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
                        }
                        applyHorizontalFocus(
                            layoutDirection = layoutDirection,
                            start = resolvedWeatherFocusRequester,
                            end = FocusRequester.Cancel,
                        )
                        if (uiState.isFavoritesLoaded && favoritesFocusRequester != null) {
                            down = favoritesFocusRequester
                        } else if (!uiState.isFavoritesLoaded) {
                            down = FocusRequester.Cancel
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
    val currentBg = if (isFocused) scheme.itemFocusedBg else bg
    val isLightBg = currentBg.luminance() > 0.5f
    val fg = if (isFocused) scheme.itemFocusedText else scheme.onSurface
    val envelopeIconRes = if (isRevealed) {
        R.drawable.ic_message_envelope_open
    } else {
        R.drawable.ic_message_envelope
    }
    val envelopeTint = if (isRevealed) {
        if (isLightBg) Color(0xFF16A34A) else Color(0xFF22C55E)
    } else {
        if (isLightBg) Color(0xFFDC2626) else Color(0xFFEF4444)
    }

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
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painter = painterResource(id = envelopeIconRes),
                contentDescription = null,
                tint = envelopeTint,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message.promptText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 20.sp,
                ),
                color = fg,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                text = if (scheme.profile.isNothing) {
                    "OK"
                } else {
                    stringResource(R.string.personal_message_tap_to_reveal)
                },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = scheme.labelFont,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = if (isFocused) {
                    scheme.itemFocusedText
                } else if (isDot) {
                    scheme.accent
                } else {
                    scheme.primary
                },
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun formatWeatherCompact(state: WeatherState): String {
    if (!state.isConfigured) {
        return stringResource(R.string.home_weather_set_city)
    }
    if (state.isLoading && state.temperatureCelsius == null) {
        return stringResource(R.string.weather_loading)
    }
    val temp = state.temperatureCelsius ?: return stringResource(R.string.weather_error)
    val condition = stringResource(state.conditionLabelRes())
    val suffix = if (state.isStale) " · " + stringResource(R.string.weather_stale) else ""
    return "$temp°C $condition$suffix"
}

/**
 * Prateleira de Aplicações Favoritas justa + botão discreto `+ Gerir` no fim da fila.
 */
@Composable
private fun HomeFavoritesShelf(
    hasDynamicScene: Boolean,
    favoriteApps: List<InstalledApp>,
    isFavoritesLoaded: Boolean,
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
    restoreFavoriteFocusRequester: FocusRequester? = null,
    restoreFavoritePackage: String? = null,
    manageFavoritesFocusRequester: FocusRequester? = null,
    onFavoriteFocused: (String) -> Unit = {},
    topRightCardFocusRequester: FocusRequester? = null,
    weatherFocusRequester: FocusRequester? = null,
    hasTopRightCard: Boolean = false,
    firstVisibleFavoriteIndex: Int = 0,
    showLabels: Boolean = true,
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
                    .padding(horizontal = 48.dp)
                    .background(scheme.sheetSurface, RoundedCornerShape(14.dp))
                    .border(1.dp, scheme.sheetBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.apps_move_mode_banner, moveMode.label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                PureGFilterChip(
                    label = stringResource(R.string.apps_move_mode_done),
                    selected = true,
                    onClick = onFinishMoveMode,
                )
            }
        }

        val dockPlaceholderHeight =
            (iconMetrics.rowCardWidth / iconMetrics.shape.aspectRatio) +
                (if (showLabels) 26.dp else 0.dp) +
                24.dp

        if (!isFavoritesLoaded) {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dockPlaceholderHeight),
            )
        } else if (favoriteApps.isEmpty()) {
            val emptyUpTarget = weatherFocusRequester ?: if (hasTopRightCard && topRightCardFocusRequester != null) {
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
            val tileLabelColor = when {
                hasDynamicScene -> scheme.wallpaperText
                scheme.isDay -> scheme.onSurface
                else -> scheme.wallpaperText
            }
            // Dock justa aos ícones (`12.dp` vertical interno) alinhada aos 48.dp laterais.
            val rowContentPadding = PaddingValues(horizontal = 48.dp, vertical = 12.dp)

            val favoritesRow: @Composable () -> Unit = {
                val ultraLight = LocalPerformanceProfile.current.ultraLightActive
                LazyRow(
                    state = favoritesRowState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalFadingEdges(startWidth = 22.dp, endWidth = 22.dp, enabled = !ultraLight),
                    contentPadding = rowContentPadding,
                    horizontalArrangement = Arrangement.spacedBy(iconMetrics.rowSpacing),
                    verticalAlignment = Alignment.Top,
                ) {
                    itemsIndexed(
                        items = favoriteApps,
                        key = { _, app -> app.packageName },
                        contentType = { _, _ -> "favorite_app" },
                    ) { index, app ->
                        val upTarget = if (
                            hasTopRightCard &&
                            topRightCardFocusRequester != null &&
                            index >= 2
                        ) {
                            topRightCardFocusRequester
                        } else {
                            weatherFocusRequester ?: topBarFocusRequester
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
                            showLabel = showLabels,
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
                                .then(
                                    if (restoreFavoriteFocusRequester != null && app.packageName == restoreFavoritePackage) {
                                        Modifier.focusRequester(restoreFavoriteFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                )
                                .onFocusChanged { if (it.isFocused) onFavoriteFocused(app.packageName) }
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
                                weatherFocusRequester ?: topBarFocusRequester
                            }
                            HomeManageFavoritesButton(
                                scheme = scheme,
                                iconMetrics = iconMetrics,
                                showLabels = showLabels,
                                useLightTrayInk = false,
                                onClick = onBrowseApps,
                                modifier = Modifier
                                    .then(
                                        if (manageFavoritesFocusRequester != null) {
                                            Modifier.focusRequester(manageFavoritesFocusRequester)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .focusProperties {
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

            favoritesRow()
        }
    }
}

@Composable
private fun HomeManageFavoritesButton(
    scheme: PureGVisualScheme,
    iconMetrics: AppIconMetrics,
    showLabels: Boolean,
    useLightTrayInk: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    var isFocused by remember { mutableStateOf(false) }
    val shape = iconMetrics.shape.composeShape()
    val labelText = stringResource(R.string.home_favorites_manage_short)
    val isNothingDay = scheme.profile.isNothing && scheme.isDay
    val restingContainer = when {
        isNothingDay -> Color.White.copy(alpha = 0.64f)
        useLightTrayInk -> scheme.surfaceContainerHigh.copy(alpha = 0.72f)
        else -> scheme.hudSurface
    }
    val restingInk = when {
        isNothingDay -> scheme.onSurface
        useLightTrayInk -> scheme.onSurfaceVariant
        else -> scheme.wallpaperTextMuted
    }
    val tintColor = if (isFocused) scheme.itemFocusedText else restingInk
    val restingBorder = when {
        isNothingDay -> Border(BorderStroke(1.dp, scheme.sheetBorder), shape = shape)
        scheme.profile.isNothing -> Border(BorderStroke(1.dp, scheme.sheetBorder), shape = shape)
        else -> Border.None
    }
    val labelReserve = with(LocalDensity.current) {
        MaterialTheme.typography.bodyMedium.lineHeight.toDp()
    }

    Column(
        modifier = Modifier.width(iconMetrics.rowCardWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            onClick = onClick,
            modifier = modifier
                .semantics { testTag = "home_manage_favorites" }
                .fillMaxWidth()
                .aspectRatio(iconMetrics.shape.aspectRatio)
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
                border = restingBorder,
                focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
            ),
            scale = ClickableSurfaceDefaults.scale(
                focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = labelText,
                    tint = if (isNothingDay && !isFocused) scheme.accent else tintColor,
                    modifier = Modifier.size(18.dp),
                )
                val displayText = labelText.removePrefix("+ ")
                Text(
                    text = if (scheme.profile.isNothing) displayText.uppercase() else displayText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = if (scheme.profile.isNothing) scheme.headlineFont else scheme.labelFont,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = tintColor,
                    maxLines = 1,
                )
            }
        }
        if (showLabels) {
            Spacer(modifier = Modifier.height(labelReserve))
        }
    }
}
