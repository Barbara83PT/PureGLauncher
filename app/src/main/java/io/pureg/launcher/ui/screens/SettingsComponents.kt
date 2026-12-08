package io.pureg.launcher.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import io.pureg.launcher.ui.theme.PureGPillShape
import io.pureg.launcher.ui.theme.iconBadgeShapeForTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.debloat.DebloatFeatureProvider
import io.pureg.launcher.feature.dns.PrivateDnsMode
import io.pureg.launcher.feature.personalmessage.PersonalMessageSyncStatus
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.wallpaper.ui.WallpaperSettingsScreen
import io.pureg.launcher.feature.watchnext.WatchNextPermissionSource
import io.pureg.launcher.feature.watchnext.WatchNextServiceSettingItem
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.about.AboutSettingsPane
import io.pureg.launcher.ui.components.FocusSelectionDebouncer
import io.pureg.launcher.ui.components.PersonalMessageUrlDialog
import io.pureg.launcher.ui.components.PrivateDnsDialog
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.PureGScreensaverOverlay
import io.pureg.launcher.ui.components.PureGStatusPill
import io.pureg.launcher.ui.components.PureGSwitch
import io.pureg.launcher.ui.components.WeatherCityDialog
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.autoSelectOnFocus
import io.pureg.launcher.ui.components.rememberFocusSelectionDebouncer
import io.pureg.launcher.ui.navigation.SettingsSection
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.LocalGlassPalette
import io.pureg.launcher.ui.theme.LocalMaterialPalette
import io.pureg.launcher.ui.theme.LocalNothingPalette
import io.pureg.launcher.ui.theme.MaterialVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingVariant
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults

/**
 * Referência opcional ao botão de Definições da barra superior para que o primeiro elemento
 * do painel direito permita regressar diretamente para cima por D-Pad.
 */
internal val LocalSettingsTopBarFocusRequester = staticCompositionLocalOf<FocusRequester?> { null }

@Composable
internal fun Modifier.settingsRightPanelItemFocus(
    isFirstItem: Boolean,
    isLastItem: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    isFirstHorizontalChip: Boolean = true,
    isLastHorizontalChip: Boolean = true,
    climbToTopBar: Boolean = isFirstItem,
    onFirstItemPlaced: (() -> Unit)? = null,
): Modifier {
    val topBarFocusRequester = LocalSettingsTopBarFocusRequester.current
    val panelLayoutDirection = LocalLayoutDirection.current
    return this
        .then(
            if (isFirstItem && isFirstHorizontalChip) {
                Modifier
                    .focusRequester(rightPanelFirstItemRequester)
                    .then(
                        if (onFirstItemPlaced != null) {
                            Modifier.onGloballyPositioned { coords ->
                                if (coords.isAttached) {
                                    onFirstItemPlaced()
                                }
                            }
                        } else {
                            Modifier
                        },
                    )
            } else {
                Modifier
            },
        )
        .focusProperties {
            // Layout em 3 níveis verticais: o conteúdo ocupa toda a largura do cartão principal.
            // Limites horizontais respeitam LTR/RTL; CIMA no 1.º item regressa sempre
            // à categoria atualmente ativa na barra horizontal das Definições.
            applyHorizontalFocus(
                layoutDirection = panelLayoutDirection,
                start = if (isFirstHorizontalChip) FocusRequester.Cancel else null,
                end = if (isLastHorizontalChip) FocusRequester.Cancel else null,
            )
            if (climbToTopBar) {
                up = topBarFocusRequester ?: activeCategoryRequester
            }
            if (isLastItem) {
                down = FocusRequester.Cancel
            }
        }
}

@Composable
internal fun SettingsSubsectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            shadow = PureGTokens.TextShadow,
        ),
        color = PureGTokens.WallpaperText,
        modifier = modifier.padding(top = 6.dp, start = 4.dp),
    )
}


@Composable
internal fun SettingsActionCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
    accentColor: Color = PureGColors.Primary,
    trailingBadge: String? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val isGlass = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS
    val glassPalette = LocalGlassPalette.current
    val cardShape = if (isNothing) MaterialTheme.shapes.medium else RoundedCornerShape(18.dp)
    val titleColor = when {
        isFocused && isNothing -> PureGTokens.FocusContent
        isFocused && isGlass -> glassPalette.focusText
        else -> PureGColors.OnSurface
    }
    val subColor = when {
        isFocused && isNothing -> LocalNothingPalette.current.focusSubtext
        isFocused && isGlass -> glassPalette.focusSubtext
        else -> PureGColors.OnSurfaceMuted
    }
    val focusBg = if (isGlass && glassPalette.usePrismaGradientFocus) {
        glassPalette.focusBg
    } else {
        PureGColors.SurfaceHigh
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer,
            focusedContainerColor = focusBg,
            pressedContainerColor = focusBg,
        ),
        border = TvFocusDefaults.cardBorder(shape = cardShape),
        scale = TvFocusDefaults.cardScale(isListRow = true),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isFocused && isGlass && glassPalette.usePrismaGradientFocus) {
                        Modifier.background(PureGTokens.FocusChipBackgroundBrush, cardShape)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val badgeShape = if (isNothing) RoundedCornerShape(8.dp) else CircleShape
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(PureGColors.SurfaceLow, badgeShape),
                contentAlignment = Alignment.Center,
            ) {
                if (iconVector != null) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                    ),
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                        ),
                        color = subColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailingBadge != null) {
                PureGStatusPill(
                    text = trailingBadge,
                    containerColor = accentColor.copy(alpha = 0.16f),
                    contentColor = accentColor,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = subColor,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
internal fun SettingsToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val isGlass = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS
    val glassPalette = LocalGlassPalette.current
    val cardShape = if (isNothing) MaterialTheme.shapes.medium else RoundedCornerShape(18.dp)
    val titleColor = when {
        isFocused && isNothing -> PureGTokens.FocusContent
        isFocused && isGlass -> glassPalette.focusText
        else -> PureGColors.OnSurface
    }
    val subColor = when {
        isFocused && isNothing -> LocalNothingPalette.current.focusSubtext
        isFocused && isGlass -> glassPalette.focusSubtext
        else -> PureGColors.OnSurfaceMuted
    }
    val focusBg = if (isGlass && glassPalette.usePrismaGradientFocus) {
        glassPalette.focusBg
    } else {
        PureGColors.SurfaceHigh
    }

    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = modifier
            .fillMaxWidth()
            // Auditoria M2: expõe Role.Switch + estado ao TalkBack/uiautomator no nó merged.
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            }
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer,
            focusedContainerColor = focusBg,
            pressedContainerColor = focusBg,
        ),
        border = TvFocusDefaults.cardBorder(shape = cardShape),
        scale = TvFocusDefaults.cardScale(isListRow = true),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isFocused && isGlass && glassPalette.usePrismaGradientFocus) {
                        Modifier.background(PureGTokens.FocusChipBackgroundBrush, cardShape)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val badgeShape = if (isNothing) RoundedCornerShape(8.dp) else CircleShape
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(PureGColors.SurfaceLow, badgeShape),
                contentAlignment = Alignment.Center,
            ) {
                if (iconVector != null) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = if (checked) PureGColors.Secondary else PureGColors.Primary,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = if (checked) PureGColors.Secondary else PureGColors.Primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                    ),
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.sp,
                        ),
                        color = subColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            PureGSwitch(
                checked = checked,
                onCheckedChange = null,
                isParentFocused = isFocused,
            )
        }
    }
}

@Composable
internal fun SettingsServiceToggleCard(
    service: WatchNextServiceSettingItem,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = LocalPerformanceProfile.current
    var isFocused by remember { mutableStateOf(false) }
    val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val cardShape = if (isNothing) MaterialTheme.shapes.medium else RoundedCornerShape(18.dp)
    val iconShape = RoundedCornerShape(10.dp)
    val titleColor = if (isFocused && isNothing) PureGTokens.FocusContent else PureGColors.OnSurface
    val subColor = if (isFocused && isNothing) LocalNothingPalette.current.focusSubtext else PureGColors.OnSurfaceMuted
    val monochromeActive = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
        PureGTokens.activeGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE
    val iconRequest = remember(
        service.packageName,
        service.activityName,
        profile.preferRgb565,
        monochromeActive,
    ) {
        AppIconRequest(
            packageName = service.packageName,
            activityName = service.activityName,
            preferBanner = false,
            targetWidthPx = 88,
            targetHeightPx = 88,
            preferRgb565 = profile.preferRgb565,
            padNonAdaptiveIcon = true,
            monochromeActive = monochromeActive,
        )
    }
    val subtitle = when {
        service.availableItemsCount == 1 ->
            stringResource(R.string.settings_watch_next_service_items_one)
        service.availableItemsCount > 1 ->
            stringResource(R.string.settings_watch_next_service_items_count, service.availableItemsCount)
        else ->
            stringResource(R.string.settings_watch_next_service_no_items)
    }

    Surface(
        onClick = { onCheckedChange(!service.isEnabled) },
        modifier = modifier
            .fillMaxWidth()
            // Auditoria M2: expõe Role.Switch + estado ao TalkBack/uiautomator no nó merged.
            .semantics(mergeDescendants = true) {
                role = Role.Switch
                toggleableState = ToggleableState(service.isEnabled)
            }
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer,
            focusedContainerColor = PureGColors.SurfaceHigh,
            pressedContainerColor = PureGColors.SurfaceHigh,
        ),
        border = TvFocusDefaults.cardBorder(shape = cardShape),
        scale = TvFocusDefaults.cardScale(isListRow = true),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = Glow.None,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(iconShape)
                    .background(PureGColors.SurfaceLow),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = iconRequest,
                    contentDescription = service.appLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = service.appLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                    ),
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                    ),
                    color = subColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PureGSwitch(
                checked = service.isEnabled,
                onCheckedChange = null,
                isParentFocused = isFocused,
            )
        }
    }
}

@Composable
internal fun SettingsInfoCard(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
    accentColor: Color = PureGColors.Primary,
) {
    val cardShape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
        colors = SurfaceDefaults.colors(
            containerColor = PureGTokens.SurfacePanel,
            contentColor = PureGTokens.OnSurface,
        ),
        border = Border(BorderStroke(1.dp, PureGTokens.BorderSubtle)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(PureGColors.SurfaceLow, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (iconVector != null) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                    ),
                    color = PureGColors.OnSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                    ),
                    color = PureGColors.OnSurfaceMuted,
                )
            }
        }
    }
}

@Composable
internal fun <T> SettingsChipSelectorRow(
    title: String,
    options: List<T>,
    selectedOption: T?,
    keySelector: (T) -> String,
    labelProvider: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    isFirstRow: Boolean,
    isLastRow: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
    onFirstItemPlaced: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                shadow = PureGTokens.TextShadow,
            ),
            color = PureGTokens.WallpaperText,
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = options,
                key = { _, option -> keySelector(option) },
            ) { index, option ->
                PureGFilterChip(
                    label = labelProvider(option),
                    selected = option == selectedOption,
                    onClick = { onSelect(option) },
                    modifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = isFirstRow,
                        isLastItem = isLastRow,
                        rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                        activeCategoryRequester = activeCategoryRequester,
                        isFirstHorizontalChip = index == 0,
                        isLastHorizontalChip = index == options.lastIndex,
                        // Apenas o primeiro chip de uma fila que abre a secção sobe à barra
                        // superior. Os restantes sobem para o item anterior (a própria fila),
                        // evitando que o OK/destaque fique desalinhado do chip focado.
                        climbToTopBar = isFirstRow && index == 0,
                        onFirstItemPlaced = onFirstItemPlaced,
                    ),
                )
            }
        }
    }
}

/**
 * Secção expansível estilo Nuvio dentro do cartão único de Definições:
 * - Cabeçalho focável com ícone, título, descrição, chip de resumo e estado (`Aberta ⌄` / `Fechada ›`).
 * - Quando aberta, exibe o conteúdo interno com padding generoso para nunca cortar anéis de foco.
 */
@Composable
internal fun SettingsAccordionSection(
    title: String,
    description: String,
    summary: String,
    isOpen: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    headerModifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var headerFocused by remember { mutableStateOf(false) }
    val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val isGlass = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS
    val nothingPalette = LocalNothingPalette.current
    val glassPalette = LocalGlassPalette.current
    val sectionShape = if (isGlass) RoundedCornerShape(glassPalette.radiusSection) else MaterialTheme.shapes.medium
    val containerColor = if (isOpen) PureGTokens.SurfaceElevated else PureGTokens.SurfacePanel
    val borderColor = if (isOpen) PureGTokens.BorderStrong else PureGTokens.BorderSoft
    val titleColor = when {
        headerFocused && isNothing -> PureGTokens.FocusContent
        headerFocused && isGlass -> glassPalette.focusText
        else -> PureGTokens.OnSurface
    }
    val descColor = when {
        headerFocused && isNothing -> nothingPalette.focusSubtext
        headerFocused && isGlass -> glassPalette.focusSubtext
        else -> PureGTokens.OnSurfaceSecondary
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor, sectionShape)
            .border(1.dp, borderColor, sectionShape),
    ) {
        Surface(
            onClick = onToggle,
            modifier = headerModifier
                .fillMaxWidth()
                .onFocusChanged { headerFocused = it.isFocused },
            shape = ClickableSurfaceDefaults.shape(shape = sectionShape),
            colors = TvFocusDefaults.cardColors(
                containerColor = Color.Transparent,
                focusedContainerColor = PureGTokens.SurfaceCardFocused,
                pressedContainerColor = PureGTokens.SurfaceCardFocused,
            ),
            border = TvFocusDefaults.cardBorder(shape = sectionShape),
            scale = TvFocusDefaults.cardScale(isListRow = true),
            glow = ClickableSurfaceDefaults.glow(glow = Glow.None, focusedGlow = Glow.None),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (headerFocused && isGlass && glassPalette.usePrismaGradientFocus) {
                            Modifier.background(PureGTokens.FocusChipBackgroundBrush, sectionShape)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val badgeShape = iconBadgeShapeForTheme(PureGTokens.activeTheme)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(PureGTokens.IconBadgeContainer, badgeShape)
                        .border(1.dp, PureGTokens.IconBadgeBorder, badgeShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (iconVector != null) {
                        Icon(
                            imageVector = iconVector,
                            contentDescription = null,
                            tint = PureGTokens.IconBadgeTint,
                            modifier = Modifier.size(20.dp),
                        )
                    } else if (iconRes != null) {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = null,
                            tint = PureGTokens.IconBadgeTint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                        ),
                        color = titleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = descColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PureGStatusPill(
                    text = summary,
                    containerColor = if (headerFocused && isNothing) {
                        nothingPalette.focusContent.copy(alpha = 0.14f)
                    } else {
                        PureGTokens.SurfacePanel
                    },
                    contentColor = if (headerFocused && isNothing) {
                        nothingPalette.focusContent
                    } else {
                        PureGTokens.TextIce
                    },
                )
                PureGStatusPill(
                    text = stringResource(
                        if (isOpen) R.string.settings_section_state_open else R.string.settings_section_state_closed,
                    ),
                    containerColor = when {
                        headerFocused && isNothing -> nothingPalette.focusContent.copy(alpha = 0.18f)
                        isOpen -> PureGTokens.PrimaryContainer
                        else -> PureGTokens.SurfacePanel
                    },
                    contentColor = when {
                        headerFocused && isNothing -> nothingPalette.focusContent
                        isOpen -> PureGTokens.PrimaryFixed
                        else -> PureGTokens.OnSurfaceSecondary
                    },
                )
            }
        }

        if (isOpen) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(PureGTokens.BorderSoft),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

/**
 * Seletor visual das 3 variantes do **PureG Material** (`Tonal`, `Expressive`, `OLED / Slate`),
 * com amostra cromática e descrição fiel a `material-lab.html`.
 */
@Composable
internal fun SettingsMaterialVariantSelectorRow(
    title: String,
    selectedVariant: MaterialVariant,
    onSelect: (MaterialVariant) -> Unit,
    isFirstRow: Boolean,
    isLastRow: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val isMaterial = PureGTokens.activeTheme == MenuThemeMode.GOOGLE_TV
    val materialPalette = LocalMaterialPalette.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(shadow = PureGTokens.TextShadow),
            color = PureGTokens.WallpaperText,
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = MaterialVariant.entries,
                key = { _, variant -> variant.storedValue },
            ) { index, variant ->
                val isSelected = variant == selectedVariant
                val swatchBrush = when (variant) {
                    MaterialVariant.TONAL -> Brush.linearGradient(
                        listOf(Color(0xFF3359D4), Color(0xFF3BB8CC)),
                    )
                    MaterialVariant.EXPRESSIVE -> Brush.linearGradient(
                        listOf(Color(0xFF4F118C), Color(0xFFF420A6), Color(0xFFFA6E5F)),
                    )
                    MaterialVariant.OLED -> Brush.linearGradient(
                        listOf(Color(0xFF000000), Color(0xFF3BB8CC), Color(0xFFFFFFFF)),
                    )
                }
                val (labelRes, descRes) = when (variant) {
                    MaterialVariant.TONAL -> R.string.settings_material_variant_tonal to R.string.settings_material_variant_tonal_desc
                    MaterialVariant.EXPRESSIVE -> R.string.settings_material_variant_expressive to R.string.settings_material_variant_expressive_desc
                    MaterialVariant.OLED -> R.string.settings_material_variant_oled to R.string.settings_material_variant_oled_desc
                }
                val cardShape = MaterialTheme.shapes.small
                var isFocused by remember { mutableStateOf(false) }
                val focusWidth = if (isMaterial) materialPalette.focusRingWidth else 2.5.dp
                val oledDaySelected = isMaterial &&
                    materialPalette.variant == MaterialVariant.OLED &&
                    !materialPalette.isNight

                Surface(
                    selected = isSelected,
                    onClick = { onSelect(variant) },
                    modifier = Modifier
                        .widthIn(min = 240.dp)
                        .onFocusChanged { isFocused = it.isFocused }
                        .settingsRightPanelItemFocus(
                            isFirstItem = isFirstRow,
                            isLastItem = isLastRow,
                            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                            activeCategoryRequester = activeCategoryRequester,
                            isFirstHorizontalChip = index == 0,
                            isLastHorizontalChip = index == MaterialVariant.entries.lastIndex,
                            climbToTopBar = isFirstRow && index == 0,
                        ),
                    shape = SelectableSurfaceDefaults.shape(shape = cardShape),
                    colors = TvFocusDefaults.chipColors(),
                    border = SelectableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, PureGTokens.BorderSoft), shape = cardShape),
                        selectedBorder = Border.None,
                        focusedBorder = Border(BorderStroke(focusWidth, PureGTokens.FocusBorderBrush), shape = cardShape),
                        focusedSelectedBorder = Border(BorderStroke(focusWidth, PureGTokens.FocusBorderBrush), shape = cardShape),
                    ),
                    scale = TvFocusDefaults.chipScale(),
                ) {
                    val primaryTextColor = when {
                        isFocused -> PureGTokens.FocusContent
                        isSelected && oledDaySelected -> Color.White
                        isSelected -> PureGTokens.OnSurface
                        else -> PureGTokens.OnSurfaceSecondary
                    }
                    val subTextColor = when {
                        isFocused -> PureGTokens.FocusContent.copy(alpha = 0.85f)
                        isSelected && oledDaySelected -> Color(0xFFCBD5E1)
                        else -> PureGTokens.TextSecondaryMuted
                    }
                    Row(
                        modifier = Modifier
                            .then(
                                if (isFocused) {
                                    Modifier.background(PureGTokens.FocusChipBackgroundBrush, cardShape)
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .background(swatchBrush, CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                ),
                                color = primaryTextColor,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(descRes),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = subTextColor,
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

/**
 * Seletor visual das 3 variantes do **PureG Glass** (`Monocromo`, `Cristal`, `Prisma`),
 * com amostra cromática fiel a `glass-lab.html` e sem truncagem em tipografia monospace.
 * - **Monocromo**: vidro fosco limpo e uniforme (sem efeito espelhado/metálico)
 * - **Cristal**: translucidez leve estilo tvOS com texto #181818 em cápsulas claras de Dia
 * - **Prisma**: reflexo cromático subtil PureG nas arestas e contraste AAA
 */
@Composable
internal fun SettingsGlassVariantSelectorRow(
    title: String,
    selectedVariant: LiquidGlassVariant,
    onSelect: (LiquidGlassVariant) -> Unit,
    isFirstRow: Boolean,
    isLastRow: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val dummyFirstRequester = remember { FocusRequester() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(shadow = PureGTokens.TextShadow),
            color = PureGTokens.WallpaperText,
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = LiquidGlassVariant.entries,
                key = { _, variant -> variant.storedValue },
            ) { index, variant ->
                val isSelected = variant == selectedVariant
                val swatchBrush = when (variant) {
                    LiquidGlassVariant.MONOCHROME_ADAPTIVE -> Brush.linearGradient(
                        listOf(Color(0xFFEAEAEA), Color(0xFF181818)),
                    )
                    LiquidGlassVariant.CLEAR_GLASS -> Brush.linearGradient(
                        listOf(Color(0xFF0E1116), Color(0xFFFFFFFF)),
                    )
                    LiquidGlassVariant.OBSIDIAN_ORIGINAL -> Brush.linearGradient(
                        listOf(Color(0xFF3359D4), Color(0xFF4F118C), Color(0xFFF420A6), Color(0xFFFA6E5F), Color(0xFF3BB8CC)),
                    )
                }
                val (labelRes, descRes) = when (variant) {
                    LiquidGlassVariant.MONOCHROME_ADAPTIVE -> R.string.settings_glass_variant_monochrome to R.string.settings_glass_variant_monochrome_desc
                    LiquidGlassVariant.CLEAR_GLASS -> R.string.settings_glass_variant_cristal to R.string.settings_glass_variant_cristal_desc
                    LiquidGlassVariant.OBSIDIAN_ORIGINAL -> R.string.settings_glass_variant_prisma to R.string.settings_glass_variant_prisma_desc
                }
                val cardShape = RoundedCornerShape(10.dp)
                var isFocused by remember { mutableStateOf(false) }
                val glassPalette = LocalGlassPalette.current
                val focusWidth = glassPalette.focusRingWidth

                Surface(
                    selected = isSelected,
                    onClick = { onSelect(variant) },
                    modifier = Modifier
                        .widthIn(min = 250.dp)
                        .onFocusChanged { isFocused = it.isFocused }
                        .settingsRightPanelItemFocus(
                            isFirstItem = isFirstRow,
                            isLastItem = isLastRow,
                            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                            activeCategoryRequester = activeCategoryRequester,
                            isFirstHorizontalChip = index == 0,
                            isLastHorizontalChip = index == LiquidGlassVariant.entries.lastIndex,
                            climbToTopBar = isFirstRow && index == 0,
                        ),
                    shape = SelectableSurfaceDefaults.shape(shape = cardShape),
                    colors = TvFocusDefaults.chipColors(),
                    border = SelectableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, PureGTokens.BorderSoft), shape = cardShape),
                        selectedBorder = Border.None,
                        focusedBorder = Border(BorderStroke(focusWidth, PureGTokens.FocusBorderBrush), shape = cardShape),
                        focusedSelectedBorder = Border(BorderStroke(focusWidth, PureGTokens.FocusBorderBrush), shape = cardShape),
                    ),
                    scale = TvFocusDefaults.chipScale(),
                ) {
                    val primaryTextColor = when {
                        isFocused -> PureGTokens.FocusContent
                        isSelected -> PureGTokens.OnSurface
                        else -> PureGTokens.OnSurfaceSecondary
                    }
                    val subTextColor = when {
                        isFocused -> if (PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS) LocalNothingPalette.current.focusSubtext else PureGTokens.FocusContent.copy(alpha = 0.85f)
                        else -> PureGTokens.TextSecondaryMuted
                    }
                    Row(
                        modifier = Modifier
                            .then(
                                if (isFocused) {
                                    Modifier.background(PureGTokens.FocusChipBackgroundBrush, cardShape)
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(swatchBrush, RoundedCornerShape(6.dp))
                                .border(1.dp, PureGTokens.BorderStrong, RoundedCornerShape(6.dp)),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                ),
                                color = primaryTextColor,
                            )
                            Text(
                                text = stringResource(descRes),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = subTextColor,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Seletor visual das 3 variantes do **PureG Nothing** (`Dot`, `Glyph`, `Mono`),
 * com amostra cromática fiel a `nothing-lab.html` e sem truncagem em tipografia monospace.
 */
@Composable
internal fun SettingsNothingVariantSelectorRow(
    title: String,
    selectedVariant: NothingVariant,
    onSelect: (NothingVariant) -> Unit,
    isFirstRow: Boolean,
    isLastRow: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val nothingPalette = LocalNothingPalette.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(shadow = PureGTokens.TextShadow),
            color = PureGTokens.WallpaperText,
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = NothingVariant.entries,
                key = { _, variant -> variant.storedValue },
            ) { index, variant ->
                val isSelected = variant == selectedVariant
                val swatchBrush = when (variant) {
                    NothingVariant.DOT -> Brush.radialGradient(
                        listOf(Color(0xFFD71921), Color(0xFF111113)),
                    )
                    NothingVariant.GLYPH -> Brush.linearGradient(
                        listOf(Color(0xFF1C212B), Color(0xFFEDF2FF)),
                    )
                    NothingVariant.MONO -> Brush.linearGradient(
                        listOf(Color(0xFF000000), Color(0xFFFFFFFF)),
                    )
                }
                val (labelRes, descRes) = when (variant) {
                    NothingVariant.DOT -> R.string.settings_nothing_variant_dot to R.string.settings_nothing_variant_dot_desc
                    NothingVariant.GLYPH -> R.string.settings_nothing_variant_glyph to R.string.settings_nothing_variant_glyph_desc
                    NothingVariant.MONO -> R.string.settings_nothing_variant_mono to R.string.settings_nothing_variant_mono_desc
                }
                val cardShape = RoundedCornerShape(10.dp)
                var isFocused by remember { mutableStateOf(false) }
                val focusWidth = if (isNothing) nothingPalette.focusRingWidth else 2.5.dp

                Surface(
                    selected = isSelected,
                    onClick = { onSelect(variant) },
                    modifier = Modifier
                        .widthIn(min = 250.dp)
                        .onFocusChanged { isFocused = it.isFocused }
                        .settingsRightPanelItemFocus(
                            isFirstItem = isFirstRow,
                            isLastItem = isLastRow,
                            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                            activeCategoryRequester = activeCategoryRequester,
                            isFirstHorizontalChip = index == 0,
                            isLastHorizontalChip = index == NothingVariant.entries.lastIndex,
                            climbToTopBar = isFirstRow && index == 0,
                        ),
                    shape = SelectableSurfaceDefaults.shape(shape = cardShape),
                    colors = TvFocusDefaults.chipColors(),
                    border = SelectableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, PureGTokens.BorderSoft), shape = cardShape),
                        selectedBorder = Border.None,
                        focusedBorder = Border(BorderStroke(focusWidth, PureGTokens.FocusBorderBrush), shape = cardShape),
                        focusedSelectedBorder = Border(BorderStroke(focusWidth, PureGTokens.FocusBorderBrush), shape = cardShape),
                    ),
                    scale = TvFocusDefaults.chipScale(),
                ) {
                    val primaryTextColor = when {
                        isFocused -> PureGTokens.FocusContent
                        isSelected -> PureGTokens.OnSurface
                        else -> PureGTokens.OnSurfaceSecondary
                    }
                    val subTextColor = when {
                        isFocused -> if (isNothing) nothingPalette.focusSubtext else PureGTokens.FocusContent.copy(alpha = 0.85f)
                        else -> PureGTokens.TextSecondaryMuted
                    }
                    Row(
                        modifier = Modifier
                            .then(
                                if (isFocused) {
                                    Modifier.background(PureGTokens.FocusChipBackgroundBrush, cardShape)
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .background(swatchBrush, RoundedCornerShape(6.dp))
                                .border(1.dp, PureGTokens.BorderStrong, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            val badgeGlyph = when (variant) {
                                NothingVariant.DOT -> "::"
                                NothingVariant.GLYPH -> "G"
                                NothingVariant.MONO -> ""
                            }
                            if (badgeGlyph.isNotEmpty()) {
                                Text(
                                    text = badgeGlyph,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                    ),
                                    color = Color.White,
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                ),
                                color = primaryTextColor,
                            )
                            Text(
                                text = stringResource(descRes),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = subTextColor,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
    }
}
