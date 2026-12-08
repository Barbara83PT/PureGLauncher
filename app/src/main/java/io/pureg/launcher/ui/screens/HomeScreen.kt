package io.pureg.launcher.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.AppIconMetrics
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.personalmessage.ResolvedPersonalMessage
import io.pureg.launcher.feature.weather.WeatherState
import io.pureg.launcher.ui.AppTileSource
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.NothingDotMatrixClock
import io.pureg.launcher.ui.components.PersonalMessageReaderDialog
import io.pureg.launcher.ui.components.PureGActionRowCard
import io.pureg.launcher.ui.components.PureGAppIconCard
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.SelectFavoritesDialog
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.expressiveFocusChrome
import io.pureg.launcher.ui.components.sectionTitleBackdrop
import io.pureg.launcher.ui.glass.LiquidGlassClock
import io.pureg.launcher.ui.glass.liquidGlassBackground
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.LocalExpressiveVisualConfig
import io.pureg.launcher.ui.theme.LocalGlassPalette
import io.pureg.launcher.ui.theme.LocalNothingDotMatrixClockEnabled
import androidx.compose.foundation.border
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Ecrã Início (HomeScreen):
 * - Fundo com scrim escuro subtil sobre o WallpaperProvider para legibilidade cristalina sem blurs pesados
 * - 1. Zona superior: relógio (44.sp Medium) + data/meteorologia à esquerda; Cartão de Mensagem Pessoal à direita (quando ativo)
 * - 2. Zona central: prateleira horizontal de Aplicações Favoritas configurável (Forma e Tamanho)
 *
 * A fila "Continuar a Ver" vive exclusivamente no separador dedicado; o Início fica limpo
 * (barra superior + relógio/data/meteorologia + dock de Favoritas).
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
    modifier: Modifier = Modifier,
    topBarFocusRequester: FocusRequester? = null,
    firstFavoriteFocusRequester: FocusRequester? = null,
    topRightCardFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val moveMode = uiState.moveModeState?.takeIf { it.source == AppTileSource.HOME_FAVORITES }
    val personalMessageState = uiState.personalMessageState
    val listState = rememberLazyListState()
    val favoritesRowState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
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

    val revealTopHeaderModifier = Modifier.onFocusChanged { focusState ->
        if (focusState.hasFocus && listState.firstVisibleItemIndex > 0) {
            coroutineScope.launch {
                listState.animateScrollToItem(0)
            }
        }
    }

    // Scrim subtil apenas quando o fundo estático está ativo; o Wallpaper Dinâmico já inclui os seus scrims próprios
    val backgroundScrim = if (uiState.dynamicWallpaperUiState.isEnabled && uiState.dynamicWallpaperUiState.scene != null) {
        androidx.compose.ui.graphics.Color.Transparent
    } else {
        PureGColors.Background.copy(alpha = 0.30f)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundScrim),
    ) {
        val hasTopRightCard = personalMessageState.activeMessage != null && personalMessageState.isEnabled
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // 1. Zona Superior: Relógio + Meteorologia à esquerda, Mensagem Pessoal à direita (quando ativa)
            item(key = "home_top_header") {
                HomeTopHeader(
                    uiState = uiState,
                    onRevealPersonalMessage = onRevealPersonalMessage,
                    onOpenMessageReader = { message -> readerDialogMessage = message },
                    onDateChanged = onPersonalMessageDateChanged,
                    topBarFocusRequester = topBarFocusRequester,
                    favoritesFocusRequester = firstFavoriteFocusRequester,
                    topRightCardFocusRequester = topRightCardFocusRequester,
                    modifier = revealTopHeaderModifier.padding(horizontal = 48.dp),
                )
            }

            // 2. Zona Central: Aplicações Favoritas
            item(key = "home_favorites_shelf") {
                HomeFavoritesShelf(
                    favoriteApps = uiState.favoriteApps,
                    iconMetrics = uiState.appIconMetrics,
                    moveMode = moveMode,
                    favoritesRowState = favoritesRowState,
                    onLaunchApp = onLaunchApp,
                    onOpenAppMenu = onOpenAppMenu,
                    onMoveFavoriteDelta = onMoveFavoriteDelta,
                    onFinishMoveMode = onFinishMoveMode,
                    onBrowseApps = { showSelectFavoritesDialog = true },
                    topBarFocusRequester = topBarFocusRequester,
                    firstFavoriteFocusRequester = firstFavoriteFocusRequester,
                    topRightCardFocusRequester = topRightCardFocusRequester,
                    hasTopRightCard = hasTopRightCard,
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
            )
        }
    }
}

/**
 * Zona Superior:
 * - À esquerda: relógio grande e limpo (44.sp Medium) e por baixo dia da semana, data e temperatura real com ícone
 * - À direita: Cartão de Mensagem Pessoal (quando ativo e com conteúdo válido)
 */
@Composable
private fun HomeTopHeader(
    uiState: LauncherUiState,
    onRevealPersonalMessage: (String) -> Unit,
    onOpenMessageReader: (ResolvedPersonalMessage) -> Unit,
    onDateChanged: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    topBarFocusRequester: FocusRequester? = null,
    favoritesFocusRequester: FocusRequester? = null,
    topRightCardFocusRequester: FocusRequester? = null,
) {
    val personalMessageState = uiState.personalMessageState
    val cardMessage = personalMessageState.activeMessage?.takeIf { personalMessageState.isEnabled }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Esquerda: Relógio (44.sp Medium) e Data + Meteorologia (16.sp)
        HomeTopLeftStatus(
            weatherState = uiState.weatherState,
            clockTickMillis = uiState.clockTickMillis,
            onDateChanged = onDateChanged,
            modifier = Modifier.weight(1f),
        )

        // Direita: Cartão de Mensagem Pessoal (quando ativo)
        if (cardMessage != null) {
            val cardLayoutDirection = LocalLayoutDirection.current
            HomePersonalMessageCard(
                message = cardMessage,
                isRevealed = personalMessageState.isRevealed,
                onClick = {
                    if (!personalMessageState.isRevealed) {
                        onRevealPersonalMessage(cardMessage.signature)
                    } else {
                        onOpenMessageReader(cardMessage)
                    }
                },
                modifier = Modifier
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
                            applyHorizontalFocus(
                                layoutDirection = cardLayoutDirection,
                                start = topBarFocusRequester,
                            )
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
private fun HomePersonalMessageCard(
    message: ResolvedPersonalMessage,
    isRevealed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val useGlass = LocalExpressiveVisualConfig.current.enableLiquidGlassShader
    val cardShape = MaterialTheme.shapes.small
    var isFocused by remember { mutableStateOf(false) }

    val containerColor = if (isRevealed) {
        if (useGlass) Color.Transparent else PureGColors.SurfaceContainer
    } else {
        PureGColors.PrimaryContainer
    }
    val focusedContainerColor = if (isRevealed) {
        PureGTokens.SurfaceCardFocused
    } else {
        PureGTokens.SurfaceSelected
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .widthIn(min = 280.dp, max = 380.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .then(
                if (useGlass && isRevealed && !isFocused) {
                    Modifier.liquidGlassBackground(
                        shape = cardShape,
                        cornerRadius = 18.dp,
                        fallbackColor = PureGColors.SurfaceContainer,
                        baseTintColor = PureGColors.SurfaceLow,
                        interiorAlpha = 0.80f,
                        interiorMix = 0.56f,
                        bezelDp = 12.dp,
                    )
                } else {
                    Modifier
                },
            )
            .expressiveFocusChrome(
                isFocused = isFocused,
                cornerRadius = 18.dp,
                accentPrimary = PureGColors.Primary,
                accentSecondary = PureGColors.Tertiary,
                drawUnfocusedHairline = !useGlass,
            ),
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = TvFocusDefaults.cardColors(
            containerColor = containerColor,
            focusedContainerColor = focusedContainerColor,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    width = if (isRevealed) 1.dp else 1.5.dp,
                    color = if (isRevealed) PureGColors.BorderSubtle else PureGColors.Primary.copy(alpha = 0.50f),
                ),
                shape = cardShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(3.dp, PureGTokens.BorderFocused),
                shape = cardShape,
            ),
            pressedBorder = Border(
                border = BorderStroke(3.dp, PureGTokens.FocusBorderBrush),
                shape = cardShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.07f else 1.12f,
            pressedScale = if (ultraLight) 1.0f else 0.98f,
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = if (!ultraLight) {
                Glow(
                    elevationColor = PureGTokens.Primary.copy(alpha = 0.45f),
                    elevation = 16.dp,
                )
            } else {
                Glow.None
            },
        ),
    ) {
        AnimatedContent(
            targetState = isRevealed,
            transitionSpec = {
                if (ultraLight) {
                    fadeIn(tween(110)) togetherWith fadeOut(tween(90))
                } else {
                    (fadeIn(tween(220)) + expandVertically(tween(220))) togetherWith
                        fadeOut(tween(150))
                }
            },
            label = "personal_message_reveal",
        ) { revealed ->
            if (!revealed) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(
                                color = PureGColors.Primary.copy(alpha = 0.22f),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_message_envelope),
                            contentDescription = null,
                            tint = PureGColors.PrimaryFixed,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = message.promptText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = PureGColors.OnBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.personal_message_tap_to_reveal),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 12.sp,
                            ),
                            color = PureGColors.PrimaryFixed.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        painter = painterResource(id = R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = PureGColors.PrimaryFixed,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(PureGColors.SurfaceLow, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_message_envelope),
                            contentDescription = null,
                            tint = PureGColors.Primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = message.messageText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 16.sp,
                            lineHeight = 21.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = PureGColors.OnBackground,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeTopLeftStatus(
    weatherState: WeatherState,
    clockTickMillis: Long,
    onDateChanged: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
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

    val weatherText = formatWeatherTemperatureLine(weatherState)
    val isNothingTheme = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val isGlassTheme = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS
    val glassPalette = LocalGlassPalette.current
    val hudFontFamily = if (isNothingTheme) FontFamily.Monospace else FontFamily.SansSerif
    val dotClockEnabled = LocalNothingDotMatrixClockEnabled.current

    if (isGlassTheme) {
        val isCristalDay = glassPalette.variant == LiquidGlassVariant.CLEAR_GLASS && !glassPalette.isNight
        val capsuleBg = if (isCristalDay) glassPalette.capsuleLight else glassPalette.panelGlass
        val capsuleTextPrimary = if (isCristalDay) glassPalette.textOnLightCapsule else glassPalette.textPrimary
        val capsuleTextSecondary = if (isCristalDay) Color(0xFF2D333D) else glassPalette.textSecondary
        val capsuleShape = RoundedCornerShape(glassPalette.radiusCard)
        Box(modifier = modifier) {
            Column(
                modifier = Modifier
                    .liquidGlassBackground(
                        shape = capsuleShape,
                        cornerRadius = glassPalette.radiusCard,
                        isCircle = false,
                        fallbackColor = capsuleBg,
                        baseTintColor = capsuleBg,
                        interiorAlpha = if (glassPalette.isLightCapsuleSurface) 0.90f else 0.72f,
                    )
                    .border(
                        width = 1.dp,
                        color = glassPalette.borderStrong,
                        shape = capsuleShape,
                    )
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isCristalDay || glassPalette.isLightCapsuleSurface) {
                    Text(
                        text = timeText,
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 48.sp,
                            lineHeight = 52.sp,
                            letterSpacing = (-1).sp,
                        ),
                        color = capsuleTextPrimary,
                    )
                } else {
                    LiquidGlassClock(
                        timeText = timeText,
                        fontSize = 48.sp,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = dateText,
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                        ),
                        color = capsuleTextSecondary,
                    )
                    Surface(
                        shape = CircleShape,
                        colors = SurfaceDefaults.colors(
                            containerColor = glassPalette.chipBg,
                            contentColor = capsuleTextPrimary,
                        ),
                        border = Border(
                            border = BorderStroke(1.dp, glassPalette.borderSoft),
                            shape = CircleShape,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_weather),
                                contentDescription = null,
                                tint = capsuleTextPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = weatherText,
                                style = TextStyle(
                                    fontFamily = FontFamily.SansSerif,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                    lineHeight = 18.sp,
                                ),
                                color = capsuleTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    } else {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isNothingTheme && dotClockEnabled) {
                NothingDotMatrixClock(timeText = timeText)
            } else if (isNothingTheme) {
                Text(
                    text = timeText,
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 46.sp,
                        lineHeight = 50.sp,
                        shadow = PureGTokens.TextShadow,
                    ),
                    color = PureGTokens.WallpaperText,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            } else {
                LiquidGlassClock(
                    timeText = timeText,
                    fontSize = 46.sp,
                )
            }
            Surface(
                shape = CircleShape,
                colors = SurfaceDefaults.colors(
                    containerColor = PureGTokens.HudSurface,
                    contentColor = PureGTokens.WallpaperText,
                ),
                border = Border(
                    border = BorderStroke(1.dp, PureGTokens.HudBorder),
                    shape = CircleShape,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = dateText,
                        style = TextStyle(
                            fontFamily = hudFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                        ),
                        color = PureGTokens.WallpaperText,
                    )
                    Text(
                        text = "·",
                        style = TextStyle(
                            fontFamily = hudFontFamily,
                            fontSize = 15.sp,
                        ),
                        color = PureGTokens.WallpaperTextMuted,
                    )
                    Icon(
                        painter = painterResource(id = R.drawable.ic_weather),
                        contentDescription = null,
                        tint = PureGTokens.Accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = weatherText,
                        style = TextStyle(
                            fontFamily = hudFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                        ),
                        color = PureGTokens.WallpaperText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun formatWeatherTemperatureLine(state: WeatherState): String {
    if (!state.isConfigured) {
        return stringResource(R.string.weather_not_configured)
    }
    if (state.isLoading && state.temperatureCelsius == null) {
        return stringResource(R.string.weather_loading)
    }
    val temp = state.temperatureCelsius ?: return stringResource(R.string.weather_error)
    val condition = stringResource(state.conditionLabelRes())
    return if (state.cityName.isNotBlank()) {
        "$temp°C · $condition (${state.cityName})"
    } else {
        "$temp°C · $condition"
    }
}

/**
 * Prateleira de Aplicações Favoritas na HomeScreen com forma/tamanho configuráveis e nomes fora do ícone.
 */
@Composable
private fun HomeFavoritesShelf(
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
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.home_favorites_title),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    shadow = PureGTokens.TextShadow,
                ),
                color = PureGTokens.WallpaperText,
                modifier = Modifier.sectionTitleBackdrop(),
            )

            if (moveMode != null) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                ) {
                    Text(
                        text = stringResource(R.string.apps_move_mode_banner, moveMode.label),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            shadow = PureGTokens.TextShadow,
                        ),
                        color = PureGTokens.Success,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    PureGFilterChip(
                        label = stringResource(R.string.apps_move_mode_done),
                        selected = true,
                        onClick = onFinishMoveMode,
                    )
                }
            } else if (favoriteApps.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.home_favorites_hint),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        shadow = PureGTokens.TextShadow,
                    ),
                    color = PureGTokens.WallpaperTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .sectionTitleBackdrop(),
                )
            }
        }

        if (favoriteApps.isEmpty()) {
            val emptyUpTarget = if (hasTopRightCard && topRightCardFocusRequester != null) {
                topRightCardFocusRequester
            } else {
                topBarFocusRequester
            }
            PureGActionRowCard(
                title = stringResource(R.string.home_favorites_empty_title),
                subtitle = stringResource(R.string.home_favorites_empty_desc),
                iconVector = Icons.Rounded.Star,
                trailingText = stringResource(R.string.home_favorites_browse_apps),
                accentColor = PureGColors.Secondary,
                onClick = onBrowseApps,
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
            // PureG Glass: contentor de vidro fosco/translúcido com borda especular fina à volta da prateleira.
            val isLiquidGlassShelf = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS
            val glassPalette = LocalGlassPalette.current
            val rowHorizontalPadding = if (isLiquidGlassShelf) 18.dp else 48.dp
            val favoritesRow: @Composable () -> Unit = {
                LazyRow(
                    state = favoritesRowState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = rowHorizontalPadding, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(iconMetrics.rowSpacing),
                ) {
                    itemsIndexed(
                        items = favoriteApps,
                        key = { _, app -> app.packageName },
                    ) { index, app ->
                        // Quando existe cartão de mensagem motivacional/diária no topo direito,
                        // subir a partir do 2.º favorito em diante (ou do único favorito) foca o
                        // cartão (e daí sobe para a aba ativa "Início").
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
                            labelColorOverride = if (isLiquidGlassShelf) glassPalette.textPrimary else null,
                            focusedLabelColorOverride = if (isLiquidGlassShelf) glassPalette.textPrimary else null,
                            surfaceModifier = Modifier
                                .then(
                                    if (index == 0 && firstFavoriteFocusRequester != null) {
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
            if (isLiquidGlassShelf) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 48.dp),
                    shape = MaterialTheme.shapes.large,
                    colors = SurfaceDefaults.colors(
                        containerColor = PureGTokens.ShelfContainer,
                    ),
                    border = Border(
                        border = BorderStroke(1.dp, PureGTokens.ShelfSpecularBorder),
                        shape = MaterialTheme.shapes.large,
                    ),
                ) {
                    favoritesRow()
                }
            } else {
                favoritesRow()
            }
        }
    }
}
