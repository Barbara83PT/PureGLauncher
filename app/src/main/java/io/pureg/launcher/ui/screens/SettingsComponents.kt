package io.pureg.launcher.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.foundation.layout.heightIn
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
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGPillShape
import io.pureg.launcher.ui.theme.iconBadgeShapeForTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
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
internal val LocalSettingsActiveCategoryFocusRequester = staticCompositionLocalOf<FocusRequester?> { null }
internal val LocalSettingsFooterFocusRequester = staticCompositionLocalOf<FocusRequester?> { null }

@Composable
internal fun Modifier.settingsRightPanelItemFocus(
    isFirstItem: Boolean,
    isLastItem: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    isFirstHorizontalChip: Boolean = true,
    isLastHorizontalChip: Boolean = true,
    climbToTopBar: Boolean = isFirstItem,
    prevSiblingFocusRequester: FocusRequester? = null,
    nextSiblingFocusRequester: FocusRequester? = null,
    onFirstItemPlaced: (() -> Unit)? = null,
): Modifier {
    val topBarFocusRequester = LocalSettingsTopBarFocusRequester.current
    val footerFocusRequester = LocalSettingsFooterFocusRequester.current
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
            // Layout em 2 colunas Master-Detail: na folha de detalhes direita, ESQUERDA (`start`)
            // regressa sempre à categoria ativa na coluna esquerda (ou ao irmão anterior);
            // CIMA no 1.º item sobe para o cabeçalho de atualização / barra superior.
            applyHorizontalFocus(
                layoutDirection = panelLayoutDirection,
                start = if (isFirstHorizontalChip) activeCategoryRequester else prevSiblingFocusRequester,
                end = if (isLastHorizontalChip) FocusRequester.Cancel else nextSiblingFocusRequester,
            )
            if (climbToTopBar) {
                up = topBarFocusRequester ?: activeCategoryRequester
            }
            if (isLastItem) {
                down = footerFocusRequester ?: FocusRequester.Cancel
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

    val panelLayoutDirection = LocalLayoutDirection.current
    val fallbackCategoryRequester = LocalSettingsActiveCategoryFocusRequester.current

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .focusProperties {
                if (fallbackCategoryRequester != null) {
                    applyHorizontalFocus(
                        layoutDirection = panelLayoutDirection,
                        start = fallbackCategoryRequester,
                        end = FocusRequester.Cancel,
                    )
                }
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

    val panelLayoutDirection = LocalLayoutDirection.current
    val fallbackCategoryRequester = LocalSettingsActiveCategoryFocusRequester.current

    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = modifier
            .fillMaxWidth()
            .focusProperties {
                if (fallbackCategoryRequester != null) {
                    applyHorizontalFocus(
                        layoutDirection = panelLayoutDirection,
                        start = fallbackCategoryRequester,
                        end = FocusRequester.Cancel,
                    )
                }
            }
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
    title: String? = null,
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
    segmented: Boolean = false,
    itemFocusRequesters: ((T) -> FocusRequester)? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val fallbackRequesters = remember(options.size) { List(options.size) { FocusRequester() } }
    val resolvedRequesters = options.mapIndexed { index, option ->
        itemFocusRequesters?.invoke(option) ?: fallbackRequesters[index]
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = scheme.headlineFont,
                ),
                color = scheme.onSurface,
            )
        }
        if (segmented) {
            // Faixa segmentada de largura total (layout Stitch): opções com o mesmo peso.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                options.forEachIndexed { index, option ->
                    PureGFilterChip(
                        label = labelProvider(option),
                        selected = option == selectedOption,
                        onClick = { onSelect(option) },
                        fillContainer = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .focusRequester(resolvedRequesters[index])
                            .settingsRightPanelItemFocus(
                                isFirstItem = isFirstRow,
                                isLastItem = isLastRow,
                                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                activeCategoryRequester = activeCategoryRequester,
                                isFirstHorizontalChip = index == 0,
                                isLastHorizontalChip = index == options.lastIndex,
                                climbToTopBar = isFirstRow,
                                prevSiblingFocusRequester = resolvedRequesters.getOrNull(index - 1),
                                nextSiblingFocusRequester = resolvedRequesters.getOrNull(index + 1),
                                onFirstItemPlaced = onFirstItemPlaced,
                            ),
                    )
                }
            }
            return@Column
        }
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
                    modifier = Modifier
                        .focusRequester(resolvedRequesters[index])
                        .settingsRightPanelItemFocus(
                            isFirstItem = isFirstRow,
                            isLastItem = isLastRow,
                            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                            activeCategoryRequester = activeCategoryRequester,
                            isFirstHorizontalChip = index == 0,
                            isLastHorizontalChip = index == options.lastIndex,
                            climbToTopBar = isFirstRow,
                            prevSiblingFocusRequester = resolvedRequesters.getOrNull(index - 1),
                            nextSiblingFocusRequester = resolvedRequesters.getOrNull(index + 1),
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
    val scheme = LocalPureGVisualScheme.current
    val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val isGlass = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS
    val nothingPalette = LocalNothingPalette.current
    val glassPalette = LocalGlassPalette.current
    val sectionShape = if (isGlass) RoundedCornerShape(glassPalette.radiusSection) else MaterialTheme.shapes.medium
    val containerColor = if (isOpen) scheme.cardSurface else scheme.surfaceContainerLow
    val borderColor = if (isOpen) scheme.outlineVariant else scheme.sheetBorder
    val titleColor = when {
        headerFocused && isNothing -> PureGTokens.FocusContent
        headerFocused && isGlass -> glassPalette.focusText
        else -> scheme.onSurface
    }
    val descColor = when {
        headerFocused && isNothing -> nothingPalette.focusSubtext
        headerFocused && isGlass -> glassPalette.focusSubtext
        else -> scheme.onSurfaceVariant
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
                focusedContainerColor = scheme.surfaceContainerHigh,
                pressedContainerColor = scheme.surfaceContainerHigh,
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
    title: String? = null,
    selectedVariant: MaterialVariant,
    onSelect: (MaterialVariant) -> Unit,
    isFirstRow: Boolean,
    isLastRow: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
    variantFocusRequesters: Map<MaterialVariant, FocusRequester> = emptyMap(),
) {
    val isMaterial = PureGTokens.activeTheme == MenuThemeMode.GOOGLE_TV
    val materialPalette = LocalMaterialPalette.current
    val scheme = LocalPureGVisualScheme.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = scheme.headlineFont,
                ),
                color = scheme.onSurface,
            )
        }
        val fallbackRequesters = remember { List(MaterialVariant.entries.size) { FocusRequester() } }
        val variantRequesters = MaterialVariant.entries.mapIndexed { index, variant ->
            variantFocusRequesters[variant] ?: fallbackRequesters[index]
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MaterialVariant.entries.forEachIndexed { index, variant ->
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
                val cardShape = RoundedCornerShape(scheme.cardRadius)
                var isFocused by remember { mutableStateOf(false) }
                val variantIconRes = when (variant) {
                    MaterialVariant.TONAL -> R.drawable.ic_layers
                    MaterialVariant.EXPRESSIVE -> R.drawable.ic_auto_awesome
                    MaterialVariant.OLED -> R.drawable.ic_contrast
                }

                Surface(
                    selected = isSelected,
                    onClick = { onSelect(variant) },
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(variant) {
                            detectTapGestures { onSelect(variant) }
                        }
                        .focusRequester(variantRequesters[index])
                        .onFocusChanged { isFocused = it.isFocused }
                        .settingsRightPanelItemFocus(
                            isFirstItem = isFirstRow,
                            isLastItem = isLastRow,
                            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                            activeCategoryRequester = activeCategoryRequester,
                            isFirstHorizontalChip = index == 0,
                            isLastHorizontalChip = index == MaterialVariant.entries.lastIndex,
                            climbToTopBar = isFirstRow,
                            prevSiblingFocusRequester = variantRequesters.getOrNull(index - 1),
                            nextSiblingFocusRequester = variantRequesters.getOrNull(index + 1),
                        ),
                    shape = SelectableSurfaceDefaults.shape(shape = cardShape),
                    colors = SelectableSurfaceDefaults.colors(
                        containerColor = scheme.itemNormalBg,
                        contentColor = scheme.itemNormalText,
                        selectedContainerColor = scheme.itemSelectedBg,
                        selectedContentColor = scheme.itemSelectedText,
                        focusedContainerColor = scheme.itemFocusedBg,
                        focusedContentColor = scheme.itemFocusedText,
                        focusedSelectedContainerColor = scheme.itemFocusedBg,
                        focusedSelectedContentColor = scheme.itemFocusedText,
                    ),
                    border = SelectableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = cardShape),
                        selectedBorder = Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = cardShape),
                        focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
                        focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
                    ),
                    scale = SelectableSurfaceDefaults.scale(
                        focusedScale = scheme.focusScale,
                        selectedScale = 1.0f,
                        focusedSelectedScale = scheme.focusScale,
                    ),
                ) {
                    val primaryTextColor = when {
                        isFocused -> scheme.itemFocusedText
                        isSelected -> scheme.itemSelectedText
                        else -> scheme.onSurface
                    }
                    val subTextColor = when {
                        isFocused -> scheme.itemFocusedText.copy(alpha = 0.85f)
                        isSelected -> scheme.itemSelectedText.copy(alpha = 0.85f)
                        else -> scheme.onSurfaceVariant
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(swatchBrush, RoundedCornerShape(12.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(variantIconRes),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 18.sp,
                                ),
                                color = primaryTextColor,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(descRes),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont, fontSize = 13.sp),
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
    title: String? = null,
    selectedVariant: NothingVariant,
    onSelect: (NothingVariant) -> Unit,
    isFirstRow: Boolean,
    isLastRow: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
    variantFocusRequesters: Map<NothingVariant, FocusRequester> = emptyMap(),
) {
    val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
    val nothingPalette = LocalNothingPalette.current
    val scheme = LocalPureGVisualScheme.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = scheme.headlineFont,
                ),
                color = scheme.onSurface,
            )
        }
        val fallbackRequesters = remember { List(NothingVariant.entries.size) { FocusRequester() } }
        val variantRequesters = NothingVariant.entries.mapIndexed { index, variant ->
            variantFocusRequesters[variant] ?: fallbackRequesters[index]
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NothingVariant.entries.forEachIndexed { index, variant ->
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
                val cardShape = RoundedCornerShape(scheme.cardRadius)
                var isFocused by remember { mutableStateOf(false) }
                val nothingIconRes = when (variant) {
                    NothingVariant.DOT -> R.drawable.ic_layers
                    NothingVariant.GLYPH -> R.drawable.ic_auto_awesome
                    NothingVariant.MONO -> R.drawable.ic_contrast
                }

                Surface(
                    selected = isSelected,
                    onClick = { onSelect(variant) },
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(variant) {
                            detectTapGestures { onSelect(variant) }
                        }
                        .focusRequester(variantRequesters[index])
                        .onFocusChanged { isFocused = it.isFocused }
                        .settingsRightPanelItemFocus(
                            isFirstItem = isFirstRow,
                            isLastItem = isLastRow,
                            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                            activeCategoryRequester = activeCategoryRequester,
                            isFirstHorizontalChip = index == 0,
                            isLastHorizontalChip = index == NothingVariant.entries.lastIndex,
                            climbToTopBar = isFirstRow,
                            prevSiblingFocusRequester = variantRequesters.getOrNull(index - 1),
                            nextSiblingFocusRequester = variantRequesters.getOrNull(index + 1),
                        ),
                    shape = SelectableSurfaceDefaults.shape(shape = cardShape),
                    colors = SelectableSurfaceDefaults.colors(
                        containerColor = scheme.itemNormalBg,
                        contentColor = scheme.itemNormalText,
                        selectedContainerColor = scheme.itemSelectedBg,
                        selectedContentColor = scheme.itemSelectedText,
                        focusedContainerColor = scheme.itemFocusedBg,
                        focusedContentColor = scheme.itemFocusedText,
                        focusedSelectedContainerColor = scheme.itemFocusedBg,
                        focusedSelectedContentColor = scheme.itemFocusedText,
                    ),
                    border = SelectableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = cardShape),
                        selectedBorder = Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = cardShape),
                        focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
                        focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
                    ),
                    scale = SelectableSurfaceDefaults.scale(
                        focusedScale = scheme.focusScale,
                        selectedScale = 1.0f,
                        focusedSelectedScale = scheme.focusScale,
                    ),
                ) {
                    val primaryTextColor = when {
                        isFocused -> scheme.itemFocusedText
                        isSelected -> scheme.itemSelectedText
                        else -> scheme.onSurface
                    }
                    val subTextColor = when {
                        isFocused -> scheme.itemFocusedText.copy(alpha = 0.85f)
                        isSelected -> scheme.itemSelectedText.copy(alpha = 0.85f)
                        else -> scheme.onSurfaceVariant
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(swatchBrush, RoundedCornerShape(10.dp))
                                    .border(1.dp, PureGTokens.BorderStrong, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(nothingIconRes),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                ),
                                color = primaryTextColor,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(descRes),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont, fontSize = 12.sp),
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
 * Seletor visual das 3 variantes do **PureG Glass** (`Monocromo`, `Cristal`, `Prisma`),
 * com cartão de ícone + título + descrição + visto, espelhando Material/Nothing.
 */
@Composable
internal fun SettingsGlassVariantSelectorRow(
    title: String? = null,
    selectedVariant: LiquidGlassVariant,
    onSelect: (LiquidGlassVariant) -> Unit,
    isFirstRow: Boolean,
    isLastRow: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
    variantFocusRequesters: Map<LiquidGlassVariant, FocusRequester> = emptyMap(),
) {
    val scheme = LocalPureGVisualScheme.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = scheme.headlineFont,
                ),
                color = scheme.onSurface,
            )
        }
        val fallbackRequesters = remember { List(LiquidGlassVariant.entries.size) { FocusRequester() } }
        val variantRequesters = LiquidGlassVariant.entries.mapIndexed { index, variant ->
            variantFocusRequesters[variant] ?: fallbackRequesters[index]
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiquidGlassVariant.entries.forEachIndexed { index, variant ->
                val isSelected = variant == selectedVariant
                val swatchBrush = when (variant) {
                    LiquidGlassVariant.MONOCHROME_ADAPTIVE -> Brush.linearGradient(
                        listOf(Color(0xFF141C2B), Color(0xFF8A93A3), Color(0xFFFFFFFF)),
                    )
                    LiquidGlassVariant.CLEAR_GLASS -> Brush.linearGradient(
                        listOf(Color(0xFF7BD1FA), Color(0xFF3BB8CC), Color(0xFFFFFFFF)),
                    )
                    LiquidGlassVariant.OBSIDIAN_ORIGINAL -> Brush.linearGradient(
                        listOf(Color(0xFF3359D4), Color(0xFF4F118C), Color(0xFFF420A6)),
                    )
                }
                val (labelRes, descRes) = when (variant) {
                    LiquidGlassVariant.MONOCHROME_ADAPTIVE -> R.string.settings_glass_variant_monochrome to R.string.settings_glass_variant_monochrome_desc
                    LiquidGlassVariant.CLEAR_GLASS -> R.string.settings_glass_variant_cristal to R.string.settings_glass_variant_cristal_desc
                    LiquidGlassVariant.OBSIDIAN_ORIGINAL -> R.string.settings_glass_variant_prisma to R.string.settings_glass_variant_prisma_desc
                }
                val glassIconRes = when (variant) {
                    LiquidGlassVariant.MONOCHROME_ADAPTIVE -> R.drawable.ic_layers
                    LiquidGlassVariant.CLEAR_GLASS -> R.drawable.ic_auto_awesome
                    LiquidGlassVariant.OBSIDIAN_ORIGINAL -> R.drawable.ic_palette
                }
                val cardShape = RoundedCornerShape(scheme.cardRadius)
                var isFocused by remember { mutableStateOf(false) }

                Surface(
                    selected = isSelected,
                    onClick = { onSelect(variant) },
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(variant) {
                            detectTapGestures { onSelect(variant) }
                        }
                        .focusRequester(variantRequesters[index])
                        .onFocusChanged { isFocused = it.isFocused }
                        .settingsRightPanelItemFocus(
                            isFirstItem = isFirstRow,
                            isLastItem = isLastRow,
                            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                            activeCategoryRequester = activeCategoryRequester,
                            isFirstHorizontalChip = index == 0,
                            isLastHorizontalChip = index == LiquidGlassVariant.entries.lastIndex,
                            climbToTopBar = isFirstRow,
                            prevSiblingFocusRequester = variantRequesters.getOrNull(index - 1),
                            nextSiblingFocusRequester = variantRequesters.getOrNull(index + 1),
                        ),
                    shape = SelectableSurfaceDefaults.shape(shape = cardShape),
                    colors = SelectableSurfaceDefaults.colors(
                        containerColor = scheme.itemNormalBg,
                        contentColor = scheme.itemNormalText,
                        selectedContainerColor = scheme.itemSelectedBg,
                        selectedContentColor = scheme.itemSelectedText,
                        focusedContainerColor = scheme.itemFocusedBg,
                        focusedContentColor = scheme.itemFocusedText,
                        focusedSelectedContainerColor = scheme.itemFocusedBg,
                        focusedSelectedContentColor = scheme.itemFocusedText,
                    ),
                    border = SelectableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = cardShape),
                        selectedBorder = Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = cardShape),
                        focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
                        focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
                    ),
                    scale = SelectableSurfaceDefaults.scale(
                        focusedScale = scheme.focusScale,
                        selectedScale = 1.0f,
                        focusedSelectedScale = scheme.focusScale,
                    ),
                ) {
                    val primaryTextColor = when {
                        isFocused -> scheme.itemFocusedText
                        isSelected -> scheme.itemSelectedText
                        else -> scheme.onSurface
                    }
                    val subTextColor = when {
                        isFocused -> scheme.itemFocusedText.copy(alpha = 0.85f)
                        isSelected -> scheme.itemSelectedText.copy(alpha = 0.85f)
                        else -> scheme.onSurfaceVariant
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(swatchBrush, RoundedCornerShape(12.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(glassIconRes),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 17.sp,
                                ),
                                color = primaryTextColor,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(descRes),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont, fontSize = 12.sp),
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
 * Seletor de paleta de acento (3 amostras circulares + rótulo), reutilizado pelas
 * variantes Expressive (`PureG/Glacial/Coral`), Prisma (`Aurora PG/Esmeralda/Ocaso`)
 * e Glyph LED (`Clássico/Ciano/Carmesim`), com tokens Selecionado/Focado do perfil.
 */
@Composable
internal fun <T> SettingsAccentPaletteRow(
    title: String? = null,
    options: List<T>,
    selectedOption: T,
    keySelector: (T) -> String,
    labelProvider: @Composable (T) -> String,
    swatchColors: (T) -> List<Color>,
    onSelect: (T) -> Unit,
    isFirstRow: Boolean,
    isLastRow: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    modifier: Modifier = Modifier,
    itemFocusRequesters: ((T) -> FocusRequester)? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val fallbackRequesters = remember(options.size) { List(options.size) { FocusRequester() } }
    val resolvedRequesters = options.mapIndexed { index, option ->
        itemFocusRequesters?.invoke(option) ?: fallbackRequesters[index]
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.headlineFont),
                color = scheme.onSurface,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            options.forEachIndexed { index, option ->
                val isSelected = option == selectedOption
                val chipShape = RoundedCornerShape(999.dp)
                var isFocused by remember(option) { mutableStateOf(false) }
                Surface(
                    selected = isSelected,
                    onClick = { onSelect(option) },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(resolvedRequesters[index])
                        .onFocusChanged { isFocused = it.isFocused }
                        .settingsRightPanelItemFocus(
                            isFirstItem = isFirstRow,
                            isLastItem = isLastRow,
                            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                            activeCategoryRequester = activeCategoryRequester,
                            isFirstHorizontalChip = index == 0,
                            isLastHorizontalChip = index == options.lastIndex,
                            climbToTopBar = isFirstRow,
                            prevSiblingFocusRequester = resolvedRequesters.getOrNull(index - 1),
                            nextSiblingFocusRequester = resolvedRequesters.getOrNull(index + 1),
                        ),
                    shape = SelectableSurfaceDefaults.shape(shape = chipShape),
                    colors = SelectableSurfaceDefaults.colors(
                        containerColor = scheme.itemNormalBg,
                        contentColor = scheme.itemNormalText,
                        selectedContainerColor = scheme.itemSelectedBg,
                        selectedContentColor = scheme.itemSelectedText,
                        focusedContainerColor = scheme.itemFocusedBg,
                        focusedContentColor = scheme.itemFocusedText,
                        focusedSelectedContainerColor = scheme.itemFocusedBg,
                        focusedSelectedContentColor = scheme.itemFocusedText,
                    ),
                    border = SelectableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = chipShape),
                        selectedBorder = Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = chipShape),
                        focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = chipShape),
                        focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = chipShape),
                    ),
                    scale = SelectableSurfaceDefaults.scale(
                        focusedScale = scheme.focusScale,
                        selectedScale = 1.0f,
                        focusedSelectedScale = scheme.focusScale,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                            swatchColors(option).forEach { swatch ->
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .background(swatch, CircleShape)
                                        .border(1.dp, Color.White.copy(alpha = 0.40f), CircleShape),
                                )
                            }
                        }
                        Text(
                            text = labelProvider(option),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = scheme.labelFont),
                            color = when {
                                isFocused -> scheme.itemFocusedText
                                isSelected -> scheme.itemSelectedText
                                else -> scheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
